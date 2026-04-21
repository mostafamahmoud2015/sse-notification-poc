package com.example.sse.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * In-memory {@link SseEmitter} registry.
 *
 * <p>Design notes:
 * <ul>
 *   <li>Snapshot is pushed on a virtual thread so the HTTP response is fully committed first.</li>
 *   <li>A 25-second heartbeat keeps idle connections alive through proxies / firewalls.</li>
 *   <li>All sends are fire-and-forget; a failed send detaches the stale emitter.</li>
 * </ul>
 */
@Service
public class NotificationEmitterService {

    private static final Logger log = LoggerFactory.getLogger(NotificationEmitterService.class);
    private static final long SSE_TIMEOUT_MS = Duration.ofHours(12).toMillis();

    private final ConcurrentHashMap<Long, CopyOnWriteArrayList<SseEmitter>> emittersByUserId =
            new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    /**
     * Cached thread pool for fire-and-forget SSE sends and heartbeats.
     * Compatible with Java 17+; upgrade to newVirtualThreadPerTaskExecutor() when targeting Java 21.
     */
    private final ExecutorService asyncSender = Executors.newCachedThreadPool();

    public NotificationEmitterService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    // ── registration ──────────────────────────────────────────────────────────

    public SseEmitter register(long userId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emittersByUserId.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(emitter);
        Runnable detach = () -> detach(userId, emitter);
        emitter.onCompletion(detach);
        emitter.onTimeout(detach);
        emitter.onError(e -> detach.run());
        return emitter;
    }

    /**
     * Register and push the initial {@code snapshot} event asynchronously so the
     * HTTP response is committed before the first write. This prevents an
     * IllegalStateException / silent failure when the emitter is used before Spring
     * has handed the response off to the async dispatcher.
     */
    public SseEmitter registerWithSnapshot(long userId, NotificationStreamSnapshot snapshot) {
        SseEmitter emitter = register(userId);
        asyncSender.submit(() -> {
            try {
                String json = objectMapper.writeValueAsString(snapshot);
                emitter.send(SseEmitter.event().name("snapshot").data(json, MediaType.APPLICATION_JSON));
            } catch (Exception e) {
                log.warn("Failed to send SSE snapshot to user {}: {}", userId, e.getMessage());
                detach(userId, emitter);
            }
        });
        return emitter;
    }

    // ── push ──────────────────────────────────────────────────────────────────

    /**
     * Push a new-notification event to all active streams for this user.
     * Runs on a virtual thread so the transaction commit thread is not blocked.
     */
    public void sendToUser(long userId, NotificationDto dto) {
        List<SseEmitter> emitters = emittersByUserId.get(userId);
        if (emitters == null || emitters.isEmpty()) {
            log.debug("sendToUser({}): no registered emitters", userId);
            return;
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(dto);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize notification DTO", e);
        }
        for (SseEmitter emitter : List.copyOf(emitters)) {
            asyncSender.submit(() -> {
                try {
                    emitter.send(SseEmitter.event().name("notification").data(json, MediaType.APPLICATION_JSON));
                } catch (IOException ex) {
                    log.debug("SSE send to user {} failed (client disconnected): {}", userId, ex.getMessage());
                    detach(userId, emitter);
                }
            });
        }
    }

    // ── heartbeat ─────────────────────────────────────────────────────────────

    /**
     * Send an SSE comment (keep-alive) every 25 seconds to prevent idle-connection
     * timeouts in browsers, gateways, and firewalls.
     * Comments are {@code :\n\n} on the wire — EventSource ignores them.
     */
    @Scheduled(fixedDelay = 25_000)
    public void heartbeat() {
        if (emittersByUserId.isEmpty()) return;
        List<Long> userIds = new ArrayList<>(emittersByUserId.keySet());
        for (long userId : userIds) {
            List<SseEmitter> emitters = emittersByUserId.get(userId);
            if (emitters == null) continue;
            for (SseEmitter emitter : List.copyOf(emitters)) {
                asyncSender.submit(() -> {
                    try {
                        emitter.send(SseEmitter.event().comment("keep-alive"));
                    } catch (IOException e) {
                        detach(userId, emitter);
                    }
                });
            }
        }
    }

    // ── housekeeping ──────────────────────────────────────────────────────────

    private void detach(long userId, SseEmitter emitter) {
        emittersByUserId.computeIfPresent(userId, (k, list) -> {
            list.remove(emitter);
            return list.isEmpty() ? null : list;
        });
    }
}
