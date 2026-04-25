package com.hireconnect.web.client;

import com.hireconnect.web.dto.NotificationDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.UUID;

@FeignClient(
        name = "notification-service",
        path = "/api/v1/notifications",
        configuration = com.hireconnect.web.config.FeignConfig.class
)
public interface NotificationClient {

    @GetMapping("/me")
    List<NotificationDto> getMyNotifications();

    @GetMapping("/me/unread-count")
    Long getUnreadCount();

    @PatchMapping("/{notificationId}/read")
    NotificationDto markAsRead(@PathVariable("notificationId") UUID notificationId);
}
