package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class NotificationNotFoundException extends ApiException {

    public NotificationNotFoundException() {
        super(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND", "Notification not found");
    }
}