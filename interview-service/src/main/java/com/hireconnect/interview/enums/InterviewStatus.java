package com.hireconnect.interview.enums;

public enum InterviewStatus {
    SCHEDULED,
    CONFIRMED,
    RESCHEDULED,
    COMPLETED,
    CANCELLED;

    public boolean canTransitionTo(InterviewStatus nextStatus) {
        return switch (this) {
            case SCHEDULED -> nextStatus == CONFIRMED
                    || nextStatus == RESCHEDULED
                    || nextStatus == COMPLETED
                    || nextStatus == CANCELLED;
            case CONFIRMED -> nextStatus == RESCHEDULED
                    || nextStatus == COMPLETED
                    || nextStatus == CANCELLED;
            case RESCHEDULED -> nextStatus == CONFIRMED
                    || nextStatus == RESCHEDULED
                    || nextStatus == COMPLETED
                    || nextStatus == CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
