package com.rental.notification.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.common.error.NotificationNotFoundException;
import com.rental.notification.domain.Notification;
import com.rental.notification.domain.NotificationDraft;
import com.rental.notification.infrastructure.NotificationRepository;

/**
 * In-app notification inbox (approved Phase 7 decisions). create joins the
 * caller's transaction (default REQUIRED propagation), so a notification for an
 * invoice/payment/maintenance event commits atomically with the business action
 * and rolls back with it. Notifications are append-only: list, unread count,
 * and idempotent mark-read are the only operations; there is deliberately no
 * read-all (decision 8).
 */
@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional
    public void create(NotificationDraft draft) {
        notifications.save(new Notification(draft.recipientUserId(), draft.recipientTenantId(), draft.type(),
                draft.title(), draft.body(), draft.refType(), draft.refId()));
    }

    @Transactional(readOnly = true)
    public Page<Notification> listForUser(Long userId, Pageable pageable) {
        return notifications.findByRecipientUserId(userId, pageable);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notifications.countByRecipientUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        if (!notifications.existsByIdAndRecipientUserId(id, userId)) {
            throw new NotificationNotFoundException();
        }
        notifications.findById(id).ifPresent(Notification::markRead);
    }
}