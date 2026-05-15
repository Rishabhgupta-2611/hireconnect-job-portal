package com.hireconnect.job.exception;

/**
 * Thrown when a downstream service (e.g. subscription-service) is unavailable
 * or returns an unexpected error.
 */
public class DownstreamServiceException extends RuntimeException {

    public DownstreamServiceException(String message) {
        super(message);
    }
}
