package com.hireconnect.notification.message;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.UUID;

public class MessageResponse {
    private Long id;
    private UUID senderId;
    private UUID receiverId;
    private Long applicationId;
    private String content;
    private boolean isRead;
    private LocalDateTime createdAt;

    // Display-name fields – populated dynamically, never persisted
    private String senderName;
    private String receiverName;
    private String contactName;
    private String contactRole;
    private String contactCompanyName;
    private String currentUserSide;

    public MessageResponse() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public UUID getSenderId() { return senderId; }
    public void setSenderId(UUID senderId) { this.senderId = senderId; }

    public UUID getReceiverId() { return receiverId; }
    public void setReceiverId(UUID receiverId) { this.receiverId = receiverId; }

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    @JsonProperty("isRead")
    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }

    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }

    public String getContactRole() { return contactRole; }
    public void setContactRole(String contactRole) { this.contactRole = contactRole; }

    public String getContactCompanyName() { return contactCompanyName; }
    public void setContactCompanyName(String contactCompanyName) { this.contactCompanyName = contactCompanyName; }

    public String getCurrentUserSide() { return currentUserSide; }
    public void setCurrentUserSide(String currentUserSide) { this.currentUserSide = currentUserSide; }
}
