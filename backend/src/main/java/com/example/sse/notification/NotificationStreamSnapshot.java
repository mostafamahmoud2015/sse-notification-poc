package com.example.sse.notification;

import java.util.List;

/**
 * First SSE event on connect: full current inbox + unread count (same contract as REST, but pushed).
 */
public record NotificationStreamSnapshot(List<NotificationDto> notifications, long unreadCount) {
}
