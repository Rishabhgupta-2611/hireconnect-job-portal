package com.hireconnect.interview.enums;

public enum InterviewMode {
    ONLINE,
    IN_PERSON,
    PHONE;

    public boolean requiresMeetingLink() {
        return this == ONLINE;
    }

    public boolean requiresLocation() {
        return this == IN_PERSON;
    }
}
