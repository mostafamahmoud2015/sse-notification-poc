package com.example.sse.notification;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

/**
 * Orchestrates idempotent persistence and SSE fan-out. SSE is dispatched only after successful commit
 * and only when PostgreSQL reports an insert (RETURNING id). Conflicts skip both persistence and push,
 * eliminating duplicate rows and duplicate real-time deliveries for the same business key.
 */
@Service
public class NotificationService {

    private final NotificationIdempotentInsertRepository idempotentInsert;
    private final NotificationEmitterService emitterService;
    private final EventKeyFactory eventKeyFactory;

    public NotificationService(
            NotificationIdempotentInsertRepository idempotentInsert,
            NotificationEmitterService emitterService,
            EventKeyFactory eventKeyFactory
    ) {
        this.idempotentInsert = idempotentInsert;
        this.emitterService = emitterService;
        this.eventKeyFactory = eventKeyFactory;
    }

    /**
     * Idempotent create: at most one row per {@code event_key}. SSE only if insert happened.
     */
    @Transactional
    public Optional<NotificationDto> createIfAbsent(String eventKey, CreateNotificationCommand command) {
        Optional<Long> insertedId = idempotentInsert.insertIfAbsent(
                eventKey,
                command.recipientId(),
                command.title(),
                command.message(),
                command.createdAt(),
                command.referenceType(),
                command.referenceId()
        );
        if (insertedId.isEmpty()) {
            return Optional.empty();
        }
        NotificationDto dto = new NotificationDto(
                insertedId.get(),
                command.title(),
                command.message(),
                command.createdAt(),
                command.referenceType(),
                command.referenceId()
        );
        runAfterCommit(() -> emitterService.sendToUser(command.recipientId(), dto));
        return Optional.of(dto);
    }

    /**
     * Convenience helper when the key follows {@code REFERENCE_TYPE}_{refId}_{recipientId}} pattern.
     */
    @Transactional
    public Optional<NotificationDto> createIfAbsentForReference(
            String referenceType,
            long referenceId,
            long recipientId,
            String title,
            String message
    ) {
        String key = eventKeyFactory.forReference(referenceType, referenceId, recipientId);
        java.time.Instant now = java.time.Instant.now();
        return createIfAbsent(
                key,
                new CreateNotificationCommand(recipientId, title, message, referenceType, referenceId, now)
        );
    }

    private void runAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Notifications must be created inside a transaction");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
