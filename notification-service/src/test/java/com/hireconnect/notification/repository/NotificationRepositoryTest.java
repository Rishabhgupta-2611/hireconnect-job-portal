package com.hireconnect.notification.repository;

import com.hireconnect.notification.entity.Notification;
import com.hireconnect.notification.enums.NotificationChannel;
import com.hireconnect.notification.enums.NotificationStatus;
import com.hireconnect.notification.enums.NotificationType;
import com.hireconnect.notification.message.Message;
import com.hireconnect.notification.message.MessageRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.cloud.compatibility-verifier.enabled=false"
})
class NotificationRepositoryTest {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Test
    void notificationQueriesReturnUnreadCountsAndDescendingOrder() {
        UUID userId = UUID.randomUUID();
        Notification olderUnread = notificationRepository.save(notification(userId, "Older unread", null, LocalDateTime.now().minusHours(2)));
        Notification newerRead = notificationRepository.save(notification(userId, "Newer read", LocalDateTime.now().minusHours(1), LocalDateTime.now().minusMinutes(30)));

        List<Notification> notifications = notificationRepository.findAllByUserIdOrderByCreatedAtDesc(userId);

        assertThat(notifications).containsExactly(newerRead, olderUnread);
        assertThat(notificationRepository.countByUserIdAndReadAtIsNull(userId)).isEqualTo(1L);
        assertThat(notificationRepository.findByUserIdAndReadAtIsNull(userId)).containsExactly(olderUnread);
    }

    @Test
    void messageQueriesReturnMailboxAndConversationOrdering() {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();

        Message first = messageRepository.save(message(candidateId, recruiterId, "Hi recruiter", LocalDateTime.now().minusMinutes(3)));
        Message second = messageRepository.save(message(recruiterId, candidateId, "Hi candidate", LocalDateTime.now().minusMinutes(2)));
        Message unrelated = messageRepository.save(message(otherUserId, recruiterId, "Other thread", LocalDateTime.now().minusMinutes(1)));

        assertThat(messageRepository.findBySenderIdOrReceiverIdOrderByCreatedAtDesc(candidateId, candidateId))
                .containsExactly(second, first);
        assertThat(messageRepository.findConversation(candidateId, recruiterId))
                .containsExactly(first, second);
        assertThat(messageRepository.findConversation(candidateId, otherUserId)).isEmpty();
        assertThat(unrelated.getId()).isNotNull();
    }

    private Notification notification(UUID userId, String title, LocalDateTime readAt, LocalDateTime createdAt) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(NotificationType.CANDIDATE_ALERT);
        notification.setChannel(NotificationChannel.IN_APP);
        notification.setStatus(NotificationStatus.DELIVERED);
        notification.setTitle(title);
        notification.setMessage("Message for " + title);
        notification.setDeliveryAttempts(1);
        notification.setSentAt(createdAt);
        notification.setReadAt(readAt);
        notification.setCreatedAt(createdAt);
        notification.setUpdatedAt(createdAt);
        return notification;
    }

    private Message message(UUID senderId, UUID receiverId, String content, LocalDateTime createdAt) {
        Message message = new Message();
        message.setSenderId(senderId);
        message.setReceiverId(receiverId);
        message.setContent(content);
        message.setRead(false);
        message.setCreatedAt(createdAt);
        return message;
    }
}
