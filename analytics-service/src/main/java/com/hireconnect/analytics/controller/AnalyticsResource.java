package com.hireconnect.analytics.controller;

import com.hireconnect.analytics.config.AuthenticatedUser;
import com.hireconnect.analytics.dto.AnalyticsFilterRequest;
import com.hireconnect.analytics.dto.AnalyticsSummary;
import com.hireconnect.analytics.dto.JobAnalyticsResponse;
import com.hireconnect.analytics.service.AnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/analytics")
@RequiredArgsConstructor
@Validated
public class AnalyticsResource {

    private final AnalyticsService analyticsService;

    @GetMapping("/recruiter/me")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<AnalyticsSummary> getCurrentRecruiterDashboard(
            Authentication authentication,
            @Valid @ModelAttribute AnalyticsFilterRequest filterRequest
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        filterRequest.validate();
        return ResponseEntity.ok(
                analyticsService.getRecruiterSummary(currentUser, currentUser.userId(), filterRequest)
        );
    }

    @GetMapping({"/recruiter/{recruiterId}", "/recruiter/{recruiterId}/dashboard"})
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<AnalyticsSummary> getRecruiterDashboard(
            Authentication authentication,
            @PathVariable UUID recruiterId,
            @Valid @ModelAttribute AnalyticsFilterRequest filterRequest
    ) {
        filterRequest.validate();
        return ResponseEntity.ok(
                analyticsService.getRecruiterSummary(currentUser(authentication), recruiterId, filterRequest)
        );
    }

    @GetMapping({"/jobs/{jobId}", "/job/{jobId}"})
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<JobAnalyticsResponse> getJobAnalytics(
            Authentication authentication,
            @PathVariable Long jobId,
            @Valid @ModelAttribute AnalyticsFilterRequest filterRequest
    ) {
        filterRequest.validate();
        return ResponseEntity.ok(
                analyticsService.getJobAnalytics(currentUser(authentication), jobId, filterRequest)
        );
    }

    @GetMapping({"/admin", "/platform/summary"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AnalyticsSummary> getPlatformSummary(Authentication authentication) {
        return ResponseEntity.ok(
                analyticsService.getPlatformSummary(currentUser(authentication))
        );
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Authenticated user context is missing"
            );
        }
        return user;
    }
}
