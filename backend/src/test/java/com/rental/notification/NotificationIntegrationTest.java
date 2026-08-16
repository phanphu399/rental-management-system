package com.rental.notification;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.rental.billing.BillingIntegrationTestBase;
import com.rental.notification.application.NotificationService;
import com.rental.notification.domain.NotificationFactory;
import com.rental.user.domain.User;

/**
 * Phase 7 notification API tests (approved decisions 6/8): the inbox is the
 * authenticated user's own, unread-count reflects only unread rows, mark-read
 * is idempotent, and cross-user read attempts are denied (404, not a leak).
 * Trigger creation (invoice issued / payment recorded / maintenance status) is
 * asserted end-to-end in MaintenanceFlowIntegrationTest.
 */
class NotificationIntegrationTest extends BillingIntegrationTestBase {

    @Autowired
    NotificationService notificationService;

    @Test
    void inboxUnreadCountAndMarkReadAreScopedAndIdempotent() throws Exception {
        User landlord = landlord(uniqueEmail("notif-owner"));
        User tenant = landlord(uniqueEmail("notif-tenant"));
        long tenantId = Long.parseLong(createTenant(tokenFor(landlord), "Nguyen Van A"));

        notificationService.create(NotificationFactory.maintenanceStatus(tenant.getId(), tenantId, "101",
                "SUBMITTED", 100L));
        notificationService.create(NotificationFactory.maintenanceStatus(tenant.getId(), tenantId, "101",
                "COMPLETED", 100L));
        notificationService.create(NotificationFactory.maintenanceStatus(landlord.getId(), null, "101",
                "SUBMITTED", 100L));

        String tenantToken = tokenFor(tenant);
        String landlordToken = tokenFor(landlord);

        mockMvc.perform(get("/api/v1/notifications").header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(2));

        long firstId = notificationService.listForUser(tenant.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)).getContent().get(0).getId();

        mockMvc.perform(post("/api/v1/notifications/" + firstId + "/read")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        mockMvc.perform(post("/api/v1/notifications/" + firstId + "/read")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        long landlordId = notificationService.listForUser(landlord.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)).getContent().get(0).getId();
        mockMvc.perform(post("/api/v1/notifications/" + landlordId + "/read")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + landlordToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));
    }
}