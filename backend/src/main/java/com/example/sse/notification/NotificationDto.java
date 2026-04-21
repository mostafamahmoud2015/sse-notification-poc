package com.example.sse.notification;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/**
 * Payload pushed over SSE and returned by REST. {@code id} is the deduplication key for Angular.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationDto(
        Long id,
        String title,
        String message,
        Instant createdAt,
        String referenceType,
        Long referenceId
) {
}
