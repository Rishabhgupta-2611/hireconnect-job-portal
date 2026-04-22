package com.hireconnect.application.enums;

public enum ApplicationStatus {
    APPLIED,
    SHORTLISTED,
    INTERVIEW_SCHEDULED,
    OFFERED,
    REJECTED,
    WITHDRAWN;

    public boolean canTransitionTo(ApplicationStatus nextStatus) {
        return switch (this) {
            case APPLIED -> nextStatus == SHORTLISTED
                    || nextStatus == REJECTED
                    || nextStatus == WITHDRAWN;
            case SHORTLISTED -> nextStatus == INTERVIEW_SCHEDULED
                    || nextStatus == REJECTED
                    || nextStatus == WITHDRAWN;
            case INTERVIEW_SCHEDULED -> nextStatus == OFFERED
                    || nextStatus == REJECTED
                    || nextStatus == WITHDRAWN;
            case OFFERED, REJECTED, WITHDRAWN -> false;
        };
    }

    public boolean isTerminal() {
        return this == OFFERED || this == REJECTED || this == WITHDRAWN;
    }
}
