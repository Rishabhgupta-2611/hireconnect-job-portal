package com.hireconnect.notification.dto;

import com.hireconnect.notification.enums.NotificationType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public class EmailRequest {

    private UUID userId;

    @Email(message = "Invalid email address")
    @NotBlank(message = "Email is required")
    private String to;

    @NotBlank(message = "Subject is required")
    private String subject;

    @NotBlank(message = "Body is required")
    private String body;

    private NotificationType type;

    public EmailRequest() {
    }

    public EmailRequest(UUID userId, String to, String subject, String body, NotificationType type) {
        this.userId = userId;
        this.to = to;
        this.subject = subject;
        this.body = body;
        this.type = type;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getTo() {
        return to;
    }

    public void setTo(String to) {
        this.to = to;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public NotificationType getType() {
        return type;
    }

    public void setType(NotificationType type) {
        this.type = type;
    }
}
