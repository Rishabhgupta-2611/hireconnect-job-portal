package com.hireconnect.notification.message;

import com.hireconnect.notification.client.ProfileServiceClient;
import com.hireconnect.notification.config.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessageServiceImplTest {

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private ProfileServiceClient profileServiceClient;

    @InjectMocks
    private MessageServiceImpl messageService;

    @Test
    void sendMessageStoresSenderReceiverAndUnreadState() {
        UUID senderId = UUID.randomUUID();
        UUID receiverId = UUID.randomUUID();
        AuthenticatedUser sender = new AuthenticatedUser(senderId, "candidate@hireconnect.com", "CANDIDATE");
        MessageRequest request = new MessageRequest();
        request.setReceiverId(receiverId);
        request.setApplicationId(42L);
        request.setContent("Hello recruiter");

        when(messageRepository.save(any(Message.class))).thenAnswer(invocation -> {
            Message message = invocation.getArgument(0);
            message.setId(1L);
            message.setCreatedAt(LocalDateTime.now());
            return message;
        });

        MessageResponse response = messageService.sendMessage(sender, request);

        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(messageRepository).save(captor.capture());
        Message saved = captor.getValue();

        assertEquals(senderId, saved.getSenderId());
        assertEquals(receiverId, saved.getReceiverId());
        assertFalse(saved.isRead());
        assertEquals("Hello recruiter", response.getContent());
    }

    @Test
    void getConversationMapsRepositoryResults() {
        UUID userId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        Message message = new Message();
        message.setId(5L);
        message.setSenderId(userId);
        message.setReceiverId(otherUserId);
        message.setContent("Hi there");
        message.setRead(false);
        message.setCreatedAt(LocalDateTime.now());

        when(messageRepository.findConversation(userId, otherUserId)).thenReturn(List.of(message));

        List<MessageResponse> response = messageService.getConversation(
                new AuthenticatedUser(userId, "candidate@hireconnect.com", "CANDIDATE"),
                otherUserId
        );

        assertEquals(1, response.size());
        assertEquals("Hi there", response.getFirst().getContent());
    }

    @Test
    void markAsReadRejectsUsersWhoAreNotReceivers() {
        UUID senderId = UUID.randomUUID();
        UUID receiverId = UUID.randomUUID();
        Message message = new Message();
        message.setId(5L);
        message.setSenderId(senderId);
        message.setReceiverId(receiverId);
        message.setContent("Private");
        message.setCreatedAt(LocalDateTime.now());

        when(messageRepository.findById(5L)).thenReturn(Optional.of(message));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> messageService.markAsRead(
                        new AuthenticatedUser(senderId, "sender@hireconnect.com", "CANDIDATE"),
                        5L
                )
        );

        assertEquals("You can only mark your own received messages as read", exception.getMessage());
    }
}
