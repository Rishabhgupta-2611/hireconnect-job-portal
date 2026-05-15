package com.hireconnect.application.event;

import com.hireconnect.application.enums.ApplicationStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record ApplicationNotificationEvent(
        UUID applicationId,
        Long jobId,
        UUID candidateId,
        UUID recruiterId,
        ApplicationStatus status,
        LocalDateTime timestamp,
        String message
) {
}
