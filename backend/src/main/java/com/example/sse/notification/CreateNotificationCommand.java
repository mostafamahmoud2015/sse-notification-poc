package com.example.sse.notification;

import java.time.Instant;

/**
 * Values used to build a stable {@code event_key} and the persisted row.
 */
public record CreateNotificationCommand(
        long recipientId,
        String title,
        String message,
        String referenceType,
        Long referenceId,
        Instant createdAt
) {
}
