package com.hireconnect.notification.service;

import com.hireconnect.notification.config.AuthenticatedUser;
import com.hireconnect.notification.dto.EmailDeliveryResponse;
import com.hireconnect.notification.dto.EmailRequest;
import com.hireconnect.notification.dto.NotificationRequest;
import com.hireconnect.notification.dto.NotificationResponse;
import com.hireconnect.notification.dto.NotificationStatusUpdateRequest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface NotificationService {

    NotificationResponse createNotification(NotificationRequest request, AuthenticatedUser currentUser);

    NotificationResponse getNotificationById(UUID notificationId, AuthenticatedUser currentUser);

    List<NotificationResponse> getOwnNotifications(AuthenticatedUser currentUser);

    List<NotificationResponse> getNotificationsByUser(UUID userId, AuthenticatedUser currentUser);

    NotificationResponse markAsRead(UUID notificationId, AuthenticatedUser currentUser);

    NotificationResponse updateStatus(
            UUID notificationId,
            NotificationStatusUpdateRequest request,
            AuthenticatedUser currentUser
    );

    NotificationResponse retryNotification(UUID notificationId, AuthenticatedUser currentUser);

    EmailDeliveryResponse sendEmailAlert(EmailRequest request);

    long getUnreadCount(AuthenticatedUser currentUser);

    void markAllAsRead(AuthenticatedUser currentUser);

    void deleteNotification(UUID notificationId, AuthenticatedUser currentUser);

    void handleApplicationEvent(Map<String, Object> payload, String routingKey);

    void handleInterviewEvent(Map<String, Object> payload, String routingKey);

    void handleJobEvent(String message);
}
