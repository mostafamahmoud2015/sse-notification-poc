package com.example.sse.notification;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * Optional demo endpoint to trigger notifications locally. Enable with {@code --spring.profiles.active=demo}.
 * Remove or protect in real deployments.
 */
@Profile("demo")
@RestController
@RequestMapping("/api/notifications")
public class DemoNotificationController {

    private final NotificationService notificationService;

    public DemoNotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping("/demo")
    public DemoResponse createDemo(@AuthenticationPrincipal Jwt jwt, @RequestBody DemoRequest body) {
        long recipientId = Long.parseLong(jwt.getSubject());
        Optional<NotificationDto> created = notificationService.createIfAbsentForReference(
                body.referenceType(),
                body.referenceId(),
                recipientId,
                body.title(),
                body.message()
        );
        return new DemoResponse(created.isPresent(), created.orElse(null));
    }

    public record DemoRequest(String referenceType, long referenceId, String title, String message) {
    }

    public record DemoResponse(boolean inserted, NotificationDto notification) {
    }
}
