package com.hireconnect.notification.service;

import com.hireconnect.notification.config.AuthenticatedUser;
import com.hireconnect.notification.dto.EmailRequest;
import com.hireconnect.notification.dto.NotificationRequest;
import com.hireconnect.notification.dto.NotificationResponse;
import com.hireconnect.notification.dto.NotificationStatusUpdateRequest;
import com.hireconnect.notification.entity.Notification;
import com.hireconnect.notification.enums.NotificationChannel;
import com.hireconnect.notification.enums.NotificationStatus;
import com.hireconnect.notification.enums.NotificationType;
import com.hireconnect.notification.exception.InvalidNotificationStateException;
import com.hireconnect.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Mock
    private JavaMailSender mailSender;

    private NotificationServiceImpl notificationService;

    @BeforeEach
    void setUp() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
        notificationService = new NotificationServiceImpl(notificationRepository, mailSenderProvider);
        ReflectionTestUtils.setField(notificationService, "mailEnabled", false);
        ReflectionTestUtils.setField(notificationService, "fromAddress", "no-reply@hireconnect.test");
    }

    @Test
    void createNotificationAsAdminCreatesDeliveredInAppRecord() {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser admin = new AuthenticatedUser(UUID.randomUUID(), "admin@hireconnect.com", "ADMIN");
        NotificationRequest request = new NotificationRequest(
                userId,
                NotificationType.CANDIDATE_ALERT,
                NotificationChannel.IN_APP,
                "Profile Reminder",
                "Complete your profile"
        );

        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponse response = notificationService.createNotification(request, admin);

        assertEquals(userId, response.getUserId());
        assertEquals(NotificationStatus.DELIVERED, response.getStatus());
        assertEquals(1, response.getDeliveryAttempts());
        assertNotNull(response.getSentAt());
    }

    @Test
    void createNotificationRejectsNonAdminUsers() {
        NotificationRequest request = new NotificationRequest(
                UUID.randomUUID(),
                NotificationType.CANDIDATE_ALERT,
                NotificationChannel.IN_APP,
                "Reminder",
                "Complete profile"
        );

        assertThrows(
                AccessDeniedException.class,
                () -> notificationService.createNotification(
                        request,
                        new AuthenticatedUser(UUID.randomUUID(), "candidate@hireconnect.com", "CANDIDATE")
                )
        );
    }

    @Test
    void updateStatusRejectsInvalidTransition() {
        UUID notificationId = UUID.randomUUID();
        Notification notification = notification(notificationId, NotificationStatus.DELIVERED);
        when(notificationRepository.findById(notificationId)).thenReturn(Optional.of(notification));

        InvalidNotificationStateException exception = assertThrows(
                InvalidNotificationStateException.class,
                () -> notificationService.updateStatus(
                        notificationId,
                        new NotificationStatusUpdateRequest(NotificationStatus.PENDING),
                        new AuthenticatedUser(UUID.randomUUID(), "admin@hireconnect.com", "ADMIN")
                )
        );

        assertEquals("Invalid status transition from DELIVERED to PENDING", exception.getMessage());
    }

    @Test
    void retryNotificationRejectsDeliveredNotifications() {
        UUID notificationId = UUID.randomUUID();
        Notification notification = notification(notificationId, NotificationStatus.DELIVERED);
        when(notificationRepository.findById(notificationId)).thenReturn(Optional.of(notification));

        InvalidNotificationStateException exception = assertThrows(
                InvalidNotificationStateException.class,
                () -> notificationService.retryNotification(
                        notificationId,
                        new AuthenticatedUser(UUID.randomUUID(), "admin@hireconnect.com", "ADMIN")
                )
        );

        assertEquals("Delivered notifications cannot be retried", exception.getMessage());
    }

    @Test
    void sendEmailAlertWithoutPersistedNotificationReturnsSkippedWhenMailDisabled() {
        var response = notificationService.sendEmailAlert(
                new EmailRequest(null, "candidate@hireconnect.com", "Welcome", "Body", NotificationType.SYSTEM_ALERT)
        );

        assertEquals(NotificationStatus.SKIPPED, response.getStatus());
        assertEquals("Email delivery is disabled; request accepted without SMTP dispatch", response.getMessage());
        verify(notificationRepository, never()).save(any(Notification.class));
    }

    @Test
    void sendEmailAlertWithUserPersistsSkippedNotificationWhenMailDisabled() {
        UUID userId = UUID.randomUUID();
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            if (notification.getNotificationId() == null) {
                notification.setNotificationId(UUID.randomUUID());
            }
            return notification;
        });

        var response = notificationService.sendEmailAlert(
                new EmailRequest(userId, "candidate@hireconnect.com", "Welcome", "Body", NotificationType.SYSTEM_ALERT)
        );

        assertEquals(NotificationStatus.SKIPPED, response.getStatus());
        assertNotNull(response.getNotificationId());
        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    void handleInterviewConfirmedEventNotifiesCandidateAndRecruiter() {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        notificationService.handleInterviewEvent(
                Map.of(
                        "candidateId", candidateId.toString(),
                        "recruiterId", recruiterId.toString(),
                        "message", "Interview confirmed"
                ),
                "interview.confirmed"
        );

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(captor.capture());
        List<Notification> notifications = captor.getAllValues();

        assertEquals(NotificationType.INTERVIEW_CONFIRMED, notifications.get(0).getType());
        assertEquals("Interview Confirmed", notifications.get(0).getTitle());
        assertEquals(candidateId, notifications.get(0).getUserId());
        assertEquals(recruiterId, notifications.get(1).getUserId());
    }

    private Notification notification(UUID notificationId, NotificationStatus status) {
        Notification notification = new Notification();
        notification.setNotificationId(notificationId);
        notification.setUserId(UUID.randomUUID());
        notification.setType(NotificationType.SYSTEM_ALERT);
        notification.setChannel(NotificationChannel.IN_APP);
        notification.setStatus(status);
        notification.setTitle("Alert");
        notification.setMessage("Message");
        notification.setDeliveryAttempts(1);
        notification.setCreatedAt(LocalDateTime.now());
        notification.setUpdatedAt(LocalDateTime.now());
        return notification;
    }
}
