package com.hireconnect.notification.message;

import com.hireconnect.notification.config.AuthenticatedUser;

import java.util.List;
import java.util.UUID;

public interface MessageService {
    MessageResponse sendMessage(AuthenticatedUser currentUser, MessageRequest request);
    List<MessageResponse> getMyMessages(AuthenticatedUser currentUser);
    List<MessageResponse> getConversation(AuthenticatedUser currentUser, UUID otherUserId);
    void markAsRead(AuthenticatedUser currentUser, Long messageId);
}
