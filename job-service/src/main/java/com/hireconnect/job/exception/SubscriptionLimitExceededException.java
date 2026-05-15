package com.hireconnect.job.exception;

/**
 * Thrown when a recruiter tries to create a job but their subscription plan limit
 * has been reached.
 */
public class SubscriptionLimitExceededException extends RuntimeException {

    public SubscriptionLimitExceededException(String message) {
        super(message);
    }
}
