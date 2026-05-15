package com.hireconnect.interview.enums;

public enum InterviewStatus {
    SCHEDULED,
    CONFIRMED,
    RESCHEDULED,
    COMPLETED,
    CANCELLED;

    /**
     * Valid transitions as per the case-study lifecycle:
     * SCHEDULED   → CONFIRMED, RESCHEDULED, CANCELLED
     * RESCHEDULED → CONFIRMED, CANCELLED
     * CONFIRMED   → COMPLETED, CANCELLED
     * COMPLETED   → (terminal)
     * CANCELLED   → (terminal)
     */
    public boolean canTransitionTo(InterviewStatus nextStatus) {
        return switch (this) {
            case SCHEDULED -> nextStatus == CONFIRMED
                    || nextStatus == RESCHEDULED
                    || nextStatus == CANCELLED;
            case RESCHEDULED -> nextStatus == CONFIRMED
                    || nextStatus == RESCHEDULED
                    || nextStatus == CANCELLED;
            case CONFIRMED -> nextStatus == COMPLETED
                    || nextStatus == CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
