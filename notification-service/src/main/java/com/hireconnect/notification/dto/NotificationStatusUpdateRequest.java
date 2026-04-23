package com.hireconnect.notification.dto;

import com.hireconnect.notification.enums.NotificationStatus;
import jakarta.validation.constraints.NotNull;

public class NotificationStatusUpdateRequest {

    @NotNull(message = "Notification status is required")
    private NotificationStatus status;

    public NotificationStatusUpdateRequest() {
    }

    public NotificationStatusUpdateRequest(NotificationStatus status) {
        this.status = status;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public void setStatus(NotificationStatus status) {
        this.status = status;
    }
}
