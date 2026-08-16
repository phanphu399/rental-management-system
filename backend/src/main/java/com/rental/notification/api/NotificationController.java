package com.rental.notification.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.rental.notification.application.NotificationService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * In-app notification API (approved Phase 7 decisions; spec section 5/31). The
 * inbox is always the authenticated user's own (recipient_user_id). There is
 * deliberately no read-all endpoint (decision 8); mark-read is idempotent.
 * Notifications are created server-side from business events; nothing here
 * creates them.
 */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/notifications")
    public Page<NotificationResponse> list(@CurrentUserParameter CurrentUser caller,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return notificationService.listForUser(caller.id(), pageable).map(NotificationResponse::from);
    }

    @GetMapping("/notifications/unread-count")
    public UnreadCountResponse unreadCount(@CurrentUserParameter CurrentUser caller) {
        return new UnreadCountResponse(notificationService.unreadCount(caller.id()));
    }

    @PostMapping("/notifications/{id}/read")
    public void markRead(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        notificationService.markRead(caller.id(), id);
    }
}