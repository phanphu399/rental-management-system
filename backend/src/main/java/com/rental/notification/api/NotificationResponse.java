package com.rental.notification.api;

import java.time.Instant;
import com.rental.notification.domain.Notification;
import com.rental.notification.domain.NotificationType;

/**
 * In-app notification read model (approved Phase 7 decisions). readAt is null
 * until the recipient marks the notification read; the inbox is always the
 * authenticated user's own.
 */
public record NotificationResponse(Long id, NotificationType type, String title, String body, String refType,
        Long refId, Instant readAt, Instant createdAt) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getBody(), notification.getRefType(), notification.getRefId(),
                notification.getReadAt(), notification.getCreatedAt());
    }
}