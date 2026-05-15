package com.hireconnect.job.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(JobNotFoundException.class)
    public ProblemDetail handleJobNotFoundException(JobNotFoundException ex, HttpServletRequest request) {
        ProblemDetail problemDetail = problemDetail(HttpStatus.NOT_FOUND, "Job Not Found", ex.getMessage(), request);
        problemDetail.setProperty("timestamp", LocalDateTime.now());
        return problemDetail;
    }

    @ExceptionHandler({
            IllegalArgumentException.class,
            ConstraintViolationException.class,
            MethodArgumentNotValidException.class
    })
    public ProblemDetail handleBadRequest(Exception ex, HttpServletRequest request) {
        ProblemDetail problemDetail = problemDetail(HttpStatus.BAD_REQUEST, "Bad Request", messageFor(ex), request);
        if (ex instanceof MethodArgumentNotValidException validationException) {
            Map<String, String> errors = new LinkedHashMap<>();
            validationException.getBindingResult().getFieldErrors().forEach(error ->
                    errors.put(error.getField(), error.getDefaultMessage()));
            problemDetail.setProperty("errors", errors);
        }
        problemDetail.setProperty("timestamp", LocalDateTime.now());
        return problemDetail;
    }

    @ExceptionHandler(IllegalStatusTransitionException.class)
    public ProblemDetail handleIllegalStatusTransition(IllegalStatusTransitionException ex, HttpServletRequest request) {
        ProblemDetail problemDetail = problemDetail(HttpStatus.CONFLICT, "Invalid Status Transition", ex.getMessage(), request);
        problemDetail.setProperty("timestamp", LocalDateTime.now());
        return problemDetail;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex, HttpServletRequest request) {
        ProblemDetail problemDetail = problemDetail(
                HttpStatus.CONFLICT,
                "Data Integrity Violation",
                "A job with conflicting data already exists",
                request
        );
        problemDetail.setProperty("timestamp", LocalDateTime.now());
        return problemDetail;
    }

    @ExceptionHandler(SubscriptionLimitExceededException.class)
    public ProblemDetail handleSubscriptionLimitExceeded(SubscriptionLimitExceededException ex, HttpServletRequest request) {
        ProblemDetail problemDetail = problemDetail(HttpStatus.FORBIDDEN, "Subscription Limit Reached", ex.getMessage(), request);
        problemDetail.setProperty("timestamp", LocalDateTime.now());
        return problemDetail;
    }

    @ExceptionHandler(DownstreamServiceException.class)
    public ProblemDetail handleDownstreamServiceException(DownstreamServiceException ex, HttpServletRequest request) {
        ProblemDetail problemDetail = problemDetail(HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", ex.getMessage(), request);
        problemDetail.setProperty("timestamp", LocalDateTime.now());
        return problemDetail;
    }

    @ExceptionHandler({AccessDeniedException.class, AuthorizationDeniedException.class})
    public ProblemDetail handleAccessDenied(Exception ex, HttpServletRequest request) {
        ProblemDetail problemDetail = problemDetail(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage(), request);
        problemDetail.setProperty("timestamp", LocalDateTime.now());
        return problemDetail;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleException(Exception ex, HttpServletRequest request) {
        ProblemDetail problemDetail = problemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal Server Error",
                "Something went wrong while processing the request",
                request
        );
        problemDetail.setProperty("timestamp", LocalDateTime.now());
        return problemDetail;
    }

    private ProblemDetail problemDetail(HttpStatus status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(status);
        problemDetail.setTitle(title);
        problemDetail.setDetail(detail);
        problemDetail.setProperty("path", request.getRequestURI());
        return problemDetail;
    }

    private String messageFor(Exception ex) {
        if (ex instanceof MethodArgumentNotValidException) {
            return "One or more request fields are invalid";
        }
        return ex.getMessage();
    }
}
