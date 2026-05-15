package com.hireconnect.notification.service;

import com.hireconnect.notification.config.AuthenticatedUser;
import com.hireconnect.notification.dto.EmailDeliveryResponse;
import com.hireconnect.notification.dto.EmailRequest;
import com.hireconnect.notification.dto.NotificationRequest;
import com.hireconnect.notification.dto.NotificationResponse;
import com.hireconnect.notification.dto.NotificationStatusUpdateRequest;
import com.hireconnect.notification.entity.Notification;
import com.hireconnect.notification.enums.NotificationChannel;
import com.hireconnect.notification.enums.NotificationStatus;
import com.hireconnect.notification.enums.NotificationType;
import com.hireconnect.notification.exception.InvalidNotificationStateException;
import com.hireconnect.notification.exception.NotificationNotFoundException;
import com.hireconnect.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final NotificationRepository notificationRepository;
    private final JavaMailSender mailSender;

    @Value("${app.notifications.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.notifications.mail.from-address:no-reply@hireconnect.local}")
    private String fromAddress;

    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            ObjectProvider<JavaMailSender> mailSenderProvider
    ) {
        this.notificationRepository = notificationRepository;
        this.mailSender = mailSenderProvider.getIfAvailable();
    }

    @Override
    @Transactional
    public NotificationResponse createNotification(NotificationRequest request, AuthenticatedUser currentUser) {
        ensureAdmin(currentUser);
        if (request.getChannel() == NotificationChannel.EMAIL) {
            throw new IllegalArgumentException("Use /api/v1/notifications/email for email delivery requests");
        }

        Notification notification = new Notification();
        notification.setUserId(request.getUserId());
        notification.setType(request.getType());
        notification.setChannel(request.getChannel());
        notification.setTitle(normalizeRequired(request.getTitle(), "Notification title is required"));
        notification.setMessage(normalizeRequired(request.getMessage(), "Notification message is required"));
        dispatch(notification, null);

        return toResponse(notificationRepository.save(notification));
    }

    @Override
    public NotificationResponse getNotificationById(UUID notificationId, AuthenticatedUser currentUser) {
        Notification notification = getNotification(notificationId);
        assertCanAccess(currentUser, notification);
        return toResponse(notification);
    }

    @Override
    public List<NotificationResponse> getOwnNotifications(AuthenticatedUser currentUser) {
        return notificationRepository.findAllByUserIdOrderByCreatedAtDesc(currentUser.userId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<NotificationResponse> getNotificationsByUser(UUID userId, AuthenticatedUser currentUser) {
        ensureAdmin(currentUser);
        return notificationRepository.findAllByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(UUID notificationId, AuthenticatedUser currentUser) {
        Notification notification = getNotification(notificationId);
        assertCanAccess(currentUser, notification);

        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
        }

        return toResponse(notificationRepository.save(notification));
    }

    @Override
    @Transactional
    public void markAllAsRead(AuthenticatedUser currentUser) {
        List<Notification> unread =
                notificationRepository.findByUserIdAndReadAtIsNull(currentUser.userId());

        if (unread.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        unread.forEach(n -> n.setReadAt(now));
        notificationRepository.saveAll(unread);
    }

    @Override
    @Transactional
    public void deleteNotification(UUID notificationId, AuthenticatedUser currentUser) {
        Notification notification = getNotification(notificationId);
        assertCanAccess(currentUser, notification);
        notificationRepository.delete(notification);
    }

    @Override
    @Transactional
    public NotificationResponse updateStatus(
            UUID notificationId,
            NotificationStatusUpdateRequest request,
            AuthenticatedUser currentUser
    ) {
        ensureAdmin(currentUser);
        Notification notification = getNotification(notificationId);

        if (notification.getStatus() == request.getStatus()) {
            return toResponse(notification);
        }

        if (!notification.getStatus().canTransitionTo(request.getStatus())) {
            throw new InvalidNotificationStateException(
                    "Invalid status transition from "
                            + notification.getStatus()
                            + " to "
                            + request.getStatus()
            );
        }

        notification.setStatus(request.getStatus());
        if (request.getStatus() == NotificationStatus.DELIVERED && notification.getSentAt() == null) {
            notification.setSentAt(LocalDateTime.now());
        }
        if (request.getStatus() == NotificationStatus.PENDING) {
            notification.setFailureReason(null);
            notification.setSentAt(null);
        }

        return toResponse(notificationRepository.save(notification));
    }

    @Override
    @Transactional
    public NotificationResponse retryNotification(UUID notificationId, AuthenticatedUser currentUser) {
        ensureAdmin(currentUser);
        Notification notification = getNotification(notificationId);

        if (notification.getStatus() == NotificationStatus.DELIVERED) {
            throw new InvalidNotificationStateException("Delivered notifications cannot be retried");
        }

        notification.setStatus(NotificationStatus.PENDING);
        notification.setFailureReason(null);
        notification.setSentAt(null);
        dispatch(notification, null);
        return toResponse(notificationRepository.save(notification));
    }

    @Override
    @Transactional
    public EmailDeliveryResponse sendEmailAlert(EmailRequest request) {
        Notification notification = null;
        NotificationStatus status;
        String message;

        if (request.getUserId() != null) {
            notification = new Notification();
            notification.setUserId(request.getUserId());
            notification.setType(request.getType() != null ? request.getType() : NotificationType.SYSTEM_ALERT);
            notification.setChannel(NotificationChannel.EMAIL);
            notification.setRecipientAddress(normalizeRequired(request.getTo(), "Recipient email is required"));
            notification.setTitle(normalizeRequired(request.getSubject(), "Email subject is required"));
            notification.setMessage(normalizeRequired(request.getBody(), "Email body is required"));
            dispatch(notification, notification.getRecipientAddress());
            notification = notificationRepository.save(notification);
            status = notification.getStatus();
            message = notification.getStatus() == NotificationStatus.DELIVERED
                    ? "Email request processed"
                    : "Email request accepted but delivery did not complete";
        } else if (mailEnabled) {
            try {
                sendEmail(
                        normalizeRequired(request.getTo(), "Recipient email is required"),
                        request.getSubject(),
                        request.getBody()
                );
                status = NotificationStatus.DELIVERED;
                message = "Email request processed";
            } catch (Exception ex) {
                log.warn("Email delivery failed for {}: {}", request.getTo(), ex.getMessage());
                status = NotificationStatus.FAILED;
                message = "Email delivery failed: " + ex.getMessage();
            }
        } else {
            status = NotificationStatus.SKIPPED;
            message = "Email delivery is disabled; request accepted without SMTP dispatch";
        }

        return new EmailDeliveryResponse(
                notification != null ? notification.getNotificationId() : null,
                status,
                message
        );
    }

    @Override
    public long getUnreadCount(AuthenticatedUser currentUser) {
        return notificationRepository.countByUserIdAndReadAtIsNull(currentUser.userId());
    }

    @Override
    @Transactional
    public void handleApplicationEvent(Map<String, Object> payload, String routingKey) {
        UUID candidateId = parseUuid(payload.get("candidateId"));
        UUID recruiterId = parseUuid(payload.get("recruiterId"));
        String status = stringValue(payload.get("status"));

        if ("application.submitted".equals(routingKey) && recruiterId != null) {
            saveEventNotification(
                    recruiterId,
                    NotificationType.APPLICATION_SUBMITTED,
                    "New Application Submitted",
                    "A candidate submitted a new application for job " + valueOrDefault(payload.get("jobId"), "N/A")
            );
            return;
        }

        if ("application.withdrawn".equals(routingKey) && recruiterId != null) {
            saveEventNotification(
                    recruiterId,
                    NotificationType.APPLICATION_WITHDRAWN,
                    "Application Withdrawn",
                    "A candidate withdrew an application for job " + valueOrDefault(payload.get("jobId"), "N/A")
            );
            return;
        }

        if (candidateId != null && StringUtils.hasText(status)) {
            saveEventNotification(
                    candidateId,
                    NotificationType.APPLICATION_STATUS_UPDATED,
                    "Application Status Updated",
                    "Your application status is now " + status
            );
        } else {
            log.warn("Skipping application notification because the payload is incomplete: {}", payload);
        }
    }

    @Override
    @Transactional
    public void handleInterviewEvent(Map<String, Object> payload, String routingKey) {
        UUID candidateId = parseUuid(payload.get("candidateId"));
        UUID recruiterId = parseUuid(payload.get("recruiterId"));

        if (candidateId == null) {
            log.warn("Skipping interview notification because candidateId is missing: {}", payload);
            return;
        }

        String message = stringValue(payload.get("message"));
        if (!StringUtils.hasText(message)) {
            message = "Your interview has been updated";
        }

        NotificationType type = switch (routingKey) {
            case "interview.scheduled" -> NotificationType.INTERVIEW_SCHEDULED;
            case "interview.rescheduled" -> NotificationType.INTERVIEW_RESCHEDULED;
            case "interview.confirmed" -> NotificationType.INTERVIEW_CONFIRMED;
            case "interview.cancelled" -> NotificationType.INTERVIEW_CANCELLED;
            case "interview.completed" -> NotificationType.INTERVIEW_COMPLETED;
            default -> NotificationType.INTERVIEW_STATUS_UPDATED;
        };

        String title = switch (routingKey) {
            case "interview.scheduled" -> "Interview Scheduled";
            case "interview.rescheduled" -> "Interview Rescheduled";
            case "interview.confirmed" -> "Interview Confirmed";
            case "interview.cancelled" -> "Interview Cancelled";
            case "interview.completed" -> "Interview Completed";
            case "interview.status.updated" -> "Interview Status Updated";
            default -> "Interview Update";
        };

        // Notify candidate
        saveEventNotification(candidateId, type, title, message);

        // Notify recruiter for confirmed / cancelled events
        if (recruiterId != null
                && ("interview.confirmed".equals(routingKey) || "interview.cancelled".equals(routingKey))) {
            saveEventNotification(recruiterId, type, title,
                    "A candidate's interview has been " + routingKey.replace("interview.", ""));
        }
    }

    @Override
    @Transactional
    public void handleJobEvent(String message) {
        // Job-service sends a plain string message to the job-notification-queue.
        // We log it as a system-level event; no specific userId is attached.
        log.info("Received job event: {}", message);
    }

    private void saveEventNotification(UUID userId, NotificationType type, String title, String message) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setChannel(NotificationChannel.IN_APP);
        notification.setTitle(title);
        notification.setMessage(message);
        dispatch(notification, null);
        notificationRepository.save(notification);
    }

    private void dispatch(Notification notification, String emailAddress) {
        notification.setDeliveryAttempts(notification.getDeliveryAttempts() + 1);
        notification.setFailureReason(null);

        if (notification.getChannel() == NotificationChannel.IN_APP) {
            notification.setStatus(NotificationStatus.DELIVERED);
            notification.setSentAt(LocalDateTime.now());
            return;
        }

        if (!mailEnabled) {
            notification.setStatus(NotificationStatus.SKIPPED);
            notification.setFailureReason("Email delivery is disabled");
            return;
        }

        try {
            String resolvedEmail = StringUtils.hasText(emailAddress)
                    ? emailAddress
                    : notification.getRecipientAddress();
            sendEmail(resolvedEmail, notification.getTitle(), notification.getMessage());
            notification.setStatus(NotificationStatus.DELIVERED);
            notification.setSentAt(LocalDateTime.now());
        } catch (Exception ex) {
            notification.setStatus(NotificationStatus.FAILED);
            notification.setFailureReason(ex.getMessage());
        }
    }

    private void sendEmail(String to, String subject, String body) {
        if (mailSender == null) {
            throw new IllegalStateException("JavaMailSender is not configured");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(normalizeRequired(to, "Recipient email is required"));
        message.setSubject(normalizeRequired(subject, "Email subject is required"));
        message.setText(normalizeRequired(body, "Email body is required"));
        mailSender.send(message);
    }

    private Notification getNotification(UUID notificationId) {
        return notificationRepository.findById(notificationId)
                .orElseThrow(() ->
                        new NotificationNotFoundException("Notification not found with id: " + notificationId));
    }

    private void assertCanAccess(AuthenticatedUser currentUser, Notification notification) {
        if (isAdmin(currentUser)) {
            return;
        }
        if (currentUser.userId().equals(notification.getUserId())) {
            return;
        }
        throw new AccessDeniedException("You can access only your own notifications");
    }

    private void ensureAdmin(AuthenticatedUser currentUser) {
        if (!isAdmin(currentUser)) {
            throw new AccessDeniedException("Admin role is required for this action");
        }
    }

    private boolean isAdmin(AuthenticatedUser currentUser) {
        return "ADMIN".equalsIgnoreCase(currentUser.role());
    }

    private UUID parseUuid(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(String.valueOf(value));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String valueOrDefault(Object value, String fallback) {
        String resolved = stringValue(value);
        return StringUtils.hasText(resolved) ? resolved : fallback;
    }

    private String stringValue(Object value) {
        return value != null ? String.valueOf(value) : null;
    }

    private String normalizeRequired(String value, String message) {
        if (value == null) {
            throw new IllegalArgumentException(message);
        }

        String normalized = value.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return normalized;
    }

    private NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getNotificationId(),
                notification.getUserId(),
                notification.getType(),
                notification.getChannel(),
                notification.getStatus(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getSentAt(),
                notification.getReadAt(),
                notification.getCreatedAt(),
                notification.getUpdatedAt(),
                notification.getDeliveryAttempts(),
                notification.getFailureReason()
        );
    }
}