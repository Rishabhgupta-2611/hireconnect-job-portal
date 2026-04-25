package com.hireconnect.web.service.imp;

import com.hireconnect.web.client.NotificationClient;
import com.hireconnect.web.dto.NotificationDto;
import com.hireconnect.web.exception.ResourceNotFoundException;
import com.hireconnect.web.exception.ServiceUnavailableException;
import com.hireconnect.web.service.NotificationService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationServiceImp implements NotificationService {

    private final NotificationClient notificationClient;

    @Override
    public List<NotificationDto> getCurrentUserNotifications() {
        try {
            return notificationClient.getMyNotifications();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load notifications right now.");
        }
    }

    @Override
    public Long getUnreadCount() {
        try {
            return notificationClient.getUnreadCount();
        } catch (FeignException ex) {
            return 0L;
        }
    }

    @Override
    public NotificationDto markAsRead(UUID notificationId) {
        try {
            return notificationClient.markAsRead(notificationId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Notification not found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to update the notification right now.");
        }
    }
}
