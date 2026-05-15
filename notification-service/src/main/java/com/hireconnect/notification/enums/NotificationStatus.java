package com.hireconnect.notification.enums;

public enum NotificationStatus {
    PENDING,
    DELIVERED,
    FAILED,
    SKIPPED;

    public boolean canTransitionTo(NotificationStatus nextStatus) {
        return switch (this) {
            case PENDING -> nextStatus == DELIVERED || nextStatus == FAILED || nextStatus == SKIPPED;
            case FAILED, SKIPPED -> nextStatus == PENDING;
            case DELIVERED -> false;
        };
    }
}
