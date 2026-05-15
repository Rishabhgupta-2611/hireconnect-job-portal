package com.hireconnect.notification.dto;

import com.hireconnect.notification.enums.NotificationStatus;

import java.util.UUID;

public class EmailDeliveryResponse {

    private UUID notificationId;
    private NotificationStatus status;
    private String message;

    public EmailDeliveryResponse() {
    }

    public EmailDeliveryResponse(UUID notificationId, NotificationStatus status, String message) {
        this.notificationId = notificationId;
        this.status = status;
        this.message = message;
    }

    public UUID getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(UUID notificationId) {
        this.notificationId = notificationId;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public void setStatus(NotificationStatus status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
