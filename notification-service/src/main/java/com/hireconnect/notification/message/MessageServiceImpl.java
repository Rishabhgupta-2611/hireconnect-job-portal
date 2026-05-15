package com.hireconnect.notification.message;

import com.hireconnect.notification.client.ProfileServiceClient;
import com.hireconnect.notification.config.AuthenticatedUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class MessageServiceImpl implements MessageService {

    private final MessageRepository messageRepository;
    private final ProfileServiceClient profileServiceClient;

    public MessageServiceImpl(MessageRepository messageRepository,
                              ProfileServiceClient profileServiceClient) {
        this.messageRepository = messageRepository;
        this.profileServiceClient = profileServiceClient;
    }

    @Override
    @Transactional
    public MessageResponse sendMessage(AuthenticatedUser currentUser, MessageRequest request) {
        Message message = new Message();
        message.setSenderId(currentUser.userId());
        message.setReceiverId(request.getReceiverId());
        message.setApplicationId(request.getApplicationId());
        message.setContent(request.getContent());
        message.setRead(false);

        Message savedMessage = messageRepository.save(message);
        return enrichResponse(mapToResponse(savedMessage), currentUser);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageResponse> getMyMessages(AuthenticatedUser currentUser) {
        return messageRepository.findBySenderIdOrReceiverIdOrderByCreatedAtDesc(currentUser.userId(), currentUser.userId())
                .stream()
                .map(this::mapToResponse)
                .map(r -> enrichResponse(r, currentUser))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageResponse> getConversation(AuthenticatedUser currentUser, UUID otherUserId) {
        return messageRepository.findConversation(currentUser.userId(), otherUserId)
                .stream()
                .map(this::mapToResponse)
                .map(r -> enrichResponse(r, currentUser))
                .toList();
    }

    @Override
    @Transactional
    public void markAsRead(AuthenticatedUser currentUser, Long messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));

        if (!message.getReceiverId().equals(currentUser.userId())) {
            throw new AccessDeniedException("You can only mark your own received messages as read");
        }

        message.setRead(true);
        messageRepository.save(message);
    }

    private MessageResponse mapToResponse(Message message) {
        MessageResponse response = new MessageResponse();
        response.setId(message.getId());
        response.setSenderId(message.getSenderId());
        response.setReceiverId(message.getReceiverId());
        response.setApplicationId(message.getApplicationId());
        response.setContent(message.getContent());
        response.setRead(message.isRead());
        response.setCreatedAt(message.getCreatedAt());
        return response;
    }

    /**
     * Enrich a MessageResponse with display names resolved from profile-service.
     * contactName is set to the "other" party's name relative to the current user.
     * contactRole, contactCompanyName, and currentUserSide are also populated.
     * Falls back to role-based labels ("Candidate" / "Recruiter") – never raw UUIDs.
     */
    private MessageResponse enrichResponse(MessageResponse response, AuthenticatedUser currentUser) {
        UUID currentUserId = currentUser.userId();
        String currentRole = currentUser.role();

        // Determine who the "contact" (other person) is
        UUID contactId;
        boolean currentUserIsSender = currentUserId.equals(response.getSenderId());
        if (currentUserIsSender) {
            contactId = response.getReceiverId();
        } else {
            contactId = response.getSenderId();
        }

        // Set currentUserSide
        response.setCurrentUserSide(currentRole);

        try {
            // Resolve sender info
            ProfileServiceClient.ProfileInfo senderInfo = profileServiceClient.resolveProfileInfo(response.getSenderId());
            ProfileServiceClient.ProfileInfo receiverInfo = profileServiceClient.resolveProfileInfo(response.getReceiverId());

            // Set sender/receiver display names with fallbacks
            response.setSenderName(resolveName(senderInfo, currentUserIsSender ? currentRole : oppositeRole(currentRole)));
            response.setReceiverName(resolveName(receiverInfo, currentUserIsSender ? oppositeRole(currentRole) : currentRole));

            // Contact info = the other person
            ProfileServiceClient.ProfileInfo contactInfo = currentUserIsSender ? receiverInfo : senderInfo;

            if (contactInfo != null) {
                response.setContactName(contactInfo.displayName());
                response.setContactRole(contactInfo.role());
                response.setContactCompanyName(contactInfo.companyName());
            } else {
                // Fallback: use role-based label, never expose UUID
                String fallbackRole = oppositeRole(currentRole);
                response.setContactName(fallbackRole);
                response.setContactRole(fallbackRole.toUpperCase());
            }
        } catch (Exception e) {
            // If profile resolution fails entirely, use role-based fallback
            String fallbackRole = oppositeRole(currentRole);
            response.setContactName(fallbackRole);
            response.setContactRole(fallbackRole.toUpperCase());

            // Still set sender/receiver names with safe fallbacks
            if (currentUserIsSender) {
                response.setSenderName("You");
                response.setReceiverName(fallbackRole);
            } else {
                response.setSenderName(fallbackRole);
                response.setReceiverName("You");
            }
        }

        return response;
    }

    /**
     * Resolve a display name from profile info, falling back to the expected role label.
     */
    private String resolveName(ProfileServiceClient.ProfileInfo info, String expectedRole) {
        if (info != null && info.displayName() != null && !info.displayName().isBlank()) {
            return info.displayName();
        }
        // Never return a UUID – use the role as a human-readable fallback
        return expectedRole != null ? capitalize(expectedRole) : "User";
    }

    /**
     * Return the opposite role label for fallback display.
     */
    private String oppositeRole(String currentRole) {
        if ("RECRUITER".equalsIgnoreCase(currentRole)) {
            return "Candidate";
        } else if ("CANDIDATE".equalsIgnoreCase(currentRole)) {
            return "Recruiter";
        }
        return "User";
    }

    private String capitalize(String role) {
        if (role == null || role.isEmpty()) return "User";
        return role.substring(0, 1).toUpperCase() + role.substring(1).toLowerCase();
    }
}
