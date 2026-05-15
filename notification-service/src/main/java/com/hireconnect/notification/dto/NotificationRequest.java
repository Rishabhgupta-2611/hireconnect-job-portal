package com.hireconnect.notification.dto;

import com.hireconnect.notification.enums.NotificationChannel;
import com.hireconnect.notification.enums.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class NotificationRequest {

    @NotNull(message = "User ID is required")
    private UUID userId;

    @NotNull(message = "Notification type is required")
    private NotificationType type;

    @NotNull(message = "Notification channel is required")
    private NotificationChannel channel;

    @NotBlank(message = "Notification title is required")
    @Size(max = 255, message = "Notification title must be at most 255 characters")
    private String title;

    @NotBlank(message = "Notification message is required")
    @Size(max = 2000, message = "Notification message must be at most 2000 characters")
    private String message;

    public NotificationRequest() {
    }

    public NotificationRequest(
            UUID userId,
            NotificationType type,
            NotificationChannel channel,
            String title,
            String message
    ) {
        this.userId = userId;
        this.type = type;
        this.channel = channel;
        this.title = title;
        this.message = message;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public NotificationType getType() {
        return type;
    }

    public void setType(NotificationType type) {
        this.type = type;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public void setChannel(NotificationChannel channel) {
        this.channel = channel;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
