package com.hireconnect.notification.controller;

import com.hireconnect.notification.config.AuthenticatedUser;
import com.hireconnect.notification.dto.EmailDeliveryResponse;
import com.hireconnect.notification.dto.EmailRequest;
import com.hireconnect.notification.dto.NotificationRequest;
import com.hireconnect.notification.dto.NotificationResponse;
import com.hireconnect.notification.dto.NotificationStatusUpdateRequest;
import com.hireconnect.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@Validated
@Tag(name = "Notifications", description = "Notification management APIs")
public class NotificationResource {

    private final NotificationService notificationService;

    public NotificationResource(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    // ── User endpoints ─────────────────────────────────────────────────────

    @GetMapping("/me")
    @Operation(summary = "Get notifications for the current user", operationId = "getOwnNotifications")
    public ResponseEntity<List<NotificationResponse>> getMyNotifications(
            @Parameter(hidden = true) Authentication authentication
    ) {
        return ResponseEntity.ok(notificationService.getOwnNotifications(currentUser(authentication)));
    }

    @GetMapping("/me/unread-count")
    @Operation(summary = "Get unread notification count for the current user", operationId = "getOwnUnreadCount")
    public ResponseEntity<Long> getMyUnreadCount(
            @Parameter(hidden = true) Authentication authentication
    ) {
        return ResponseEntity.ok(notificationService.getUnreadCount(currentUser(authentication)));
    }

    @GetMapping("/{notificationId}")
    @Operation(summary = "Get a notification by id", operationId = "getNotificationById")
    public ResponseEntity<NotificationResponse> getNotificationById(
            @Parameter(hidden = true) Authentication authentication,
            @PathVariable UUID notificationId
    ) {
        return ResponseEntity.ok(
                notificationService.getNotificationById(notificationId, currentUser(authentication))
        );
    }

    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "Mark a notification as read", operationId = "markNotificationAsRead")
    public ResponseEntity<NotificationResponse> markAsRead(
            @Parameter(hidden = true) Authentication authentication,
            @PathVariable UUID notificationId
    ) {
        return ResponseEntity.ok(
                notificationService.markAsRead(notificationId, currentUser(authentication))
        );
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Mark all notifications as read for the current user", operationId = "markAllNotificationsAsRead")
    public ResponseEntity<Void> markAllAsRead(
            @Parameter(hidden = true) Authentication authentication
    ) {
        notificationService.markAllAsRead(currentUser(authentication));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{notificationId}")
    @Operation(summary = "Delete a notification", operationId = "deleteNotification")
    public ResponseEntity<Void> deleteNotification(
            @Parameter(hidden = true) Authentication authentication,
            @PathVariable UUID notificationId
    ) {
        notificationService.deleteNotification(notificationId, currentUser(authentication));
        return ResponseEntity.noContent().build();
    }

    // ── Internal / public endpoints ────────────────────────────────────────

    @PostMapping("/email")
    @Operation(summary = "Send an email notification", operationId = "sendEmailNotification")
    public ResponseEntity<EmailDeliveryResponse> sendEmail(@Valid @RequestBody EmailRequest request) {
        EmailDeliveryResponse response = notificationService.sendEmailAlert(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    // ── Admin endpoints ────────────────────────────────────────────────────

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a notification (Admin only)", operationId = "createNotification")
    public ResponseEntity<NotificationResponse> createNotification(
            @Parameter(hidden = true) Authentication authentication,
            @Valid @RequestBody NotificationRequest request
    ) {
        NotificationResponse response =
                notificationService.createNotification(request, currentUser(authentication));

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{notificationId}")
                .buildAndExpand(response.getNotificationId())
                .toUri();

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get notifications for a specific user (Admin only)", operationId = "getNotificationsByUser")
    public ResponseEntity<List<NotificationResponse>> getNotificationsByUser(
            @Parameter(hidden = true) Authentication authentication,
            @PathVariable UUID userId
    ) {
        return ResponseEntity.ok(
                notificationService.getNotificationsByUser(userId, currentUser(authentication))
        );
    }

    @PatchMapping("/{notificationId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update notification delivery status (Admin only)", operationId = "updateNotificationStatus")
    public ResponseEntity<NotificationResponse> updateStatus(
            @Parameter(hidden = true) Authentication authentication,
            @PathVariable UUID notificationId,
            @Valid @RequestBody NotificationStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(
                notificationService.updateStatus(notificationId, request, currentUser(authentication))
        );
    }

    @PostMapping("/{notificationId}/retry")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Retry a failed or skipped notification (Admin only)", operationId = "retryNotification")
    public ResponseEntity<NotificationResponse> retryNotification(
            @Parameter(hidden = true) Authentication authentication,
            @PathVariable UUID notificationId
    ) {
        return ResponseEntity.ok(
                notificationService.retryNotification(notificationId, currentUser(authentication))
        );
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authenticated user context is missing");
        }
        return user;
    }
}