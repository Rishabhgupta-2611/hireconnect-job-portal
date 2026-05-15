package com.hireconnect.notification.message;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public class MessageRequest {
    @NotNull(message = "Receiver ID is required")
    private UUID receiverId;

    private Long applicationId;

    @NotBlank(message = "Content cannot be blank")
    private String content;

    public MessageRequest() {}

    public UUID getReceiverId() { return receiverId; }
    public void setReceiverId(UUID receiverId) { this.receiverId = receiverId; }

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}
