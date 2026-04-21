package com.example.sse.notification;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * REST is authoritative for full history; SSE is incremental best-effort.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationEmitterService emitterService;
    private final NotificationJpaRepository notificationRepository;

    public NotificationController(
            NotificationEmitterService emitterService,
            NotificationJpaRepository notificationRepository
    ) {
        this.emitterService = emitterService;
        this.notificationRepository = notificationRepository;
    }

    /**
     * SSE stream. Authenticated user id comes from JWT {@code sub} — never from a query parameter.
     * EventSource cannot send Authorization; use {@code ?access_token=} bridged by the filter or cookie auth.
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal Jwt jwt) {
        long userId = parseUserId(jwt);
        List<NotificationDto> rows = notificationRepository
                .findRecentForRecipient(userId, PageRequest.of(0, 50))
                .stream()
                .map(NotificationController::toDto)
                .toList();
        long unread = notificationRepository.countByRecipientIdAndReadIsFalse(userId);
        return emitterService.registerWithSnapshot(userId, new NotificationStreamSnapshot(rows, unread));
    }

    /**
     * Source-of-truth reload after reconnect or initial page load.
     */
    @GetMapping
    public List<NotificationDto> list(@AuthenticationPrincipal Jwt jwt) {
        long userId = parseUserId(jwt);
        return notificationRepository
                .findRecentForRecipient(userId, PageRequest.of(0, 50))
                .stream()
                .map(NotificationController::toDto)
                .toList();
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unread(@AuthenticationPrincipal Jwt jwt) {
        long userId = parseUserId(jwt);
        return new UnreadCountResponse(notificationRepository.countByRecipientIdAndReadIsFalse(userId));
    }

    private static long parseUserId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }

    private static NotificationDto toDto(Notification n) {
        return new NotificationDto(
                n.getId(),
                n.getTitle(),
                n.getMessage(),
                n.getCreatedAt(),
                n.getReferenceType(),
                n.getReferenceId()
        );
    }
}
