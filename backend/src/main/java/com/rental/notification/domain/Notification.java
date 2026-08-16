package com.rental.notification.domain;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import com.rental.common.domain.BaseEntity;

/**
 * An in-app notification (spec section 5/31, approved Phase 7 decisions).
 * recipient_user_id is the NOT NULL inbox; recipient_tenant_id is a nullable
 * provenance reference for tenant-scoped events. Notifications are append-only:
 * the only mutation is read_at, and marking read is idempotent. ref_type/ref_id
 * link back to the originating invoice/payment/maintenance request.
 */
@Entity
@Table(name = "notification")
public class Notification extends BaseEntity {

    @Column(name = "recipient_user_id", nullable = false)
    private Long recipientUserId;

    @Column(name = "recipient_tenant_id")
    private Long recipientTenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String body;

    @Column(name = "ref_type", nullable = false)
    private String refType;

    @Column(name = "ref_id", nullable = false)
    private Long refId;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(Long recipientUserId, Long recipientTenantId, NotificationType type,
            String title, String body, String refType, Long refId) {
        this.recipientUserId = recipientUserId;
        this.recipientTenantId = recipientTenantId;
        this.type = type;
        this.title = title;
        this.body = body;
        this.refType = refType;
        this.refId = refId;
    }

    public Long getRecipientUserId() {
        return recipientUserId;
    }

    public Long getRecipientTenantId() {
        return recipientTenantId;
    }

    public NotificationType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public String getRefType() {
        return refType;
    }

    public Long getRefId() {
        return refId;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public boolean isRead() {
        return readAt != null;
    }

    public void markRead() {
        if (readAt == null) {
            readAt = Instant.now();
        }
    }
}