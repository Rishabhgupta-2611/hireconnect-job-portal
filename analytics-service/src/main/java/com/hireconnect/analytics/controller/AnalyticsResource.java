package com.hireconnect.analytics.controller;

import com.hireconnect.analytics.config.AuthenticatedUser;
import com.hireconnect.analytics.dto.AnalyticsFilterRequest;
import com.hireconnect.analytics.dto.AnalyticsSummary;
import com.hireconnect.analytics.dto.JobAnalyticsResponse;
import com.hireconnect.analytics.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
@Validated
@Tag(name = "Analytics", description = "Recruiter dashboards, per-job metrics, and platform-wide reporting APIs")
public class AnalyticsResource {

    private final AnalyticsService analyticsService;

    @GetMapping("/recruiter/me")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get current recruiter analytics",
            description = "Returns analytics summary for the currently authenticated recruiter. Supports optional date filters.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recruiter analytics returned successfully"),
            @ApiResponse(responseCode = "401", description = "Not authenticated"),
            @ApiResponse(responseCode = "403", description = "Only recruiters can access this endpoint"),
            @ApiResponse(responseCode = "503", description = "Dependent service (job-service or application-service) is unavailable")
    })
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

    @GetMapping("/recruiter/{recruiterId}")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get recruiter analytics by ID",
            description = "Returns analytics summary for a specific recruiter. Recruiters can only access their own data.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recruiter analytics returned successfully"),
            @ApiResponse(responseCode = "403", description = "Cannot access another recruiter's analytics"),
            @ApiResponse(responseCode = "503", description = "Dependent service unavailable")
    })
    public ResponseEntity<AnalyticsSummary> getRecruiterDashboard(
            Authentication authentication,
            @PathVariable @Parameter(description = "Recruiter user ID") UUID recruiterId,
            @Valid @ModelAttribute AnalyticsFilterRequest filterRequest
    ) {
        filterRequest.validate();
        return ResponseEntity.ok(
                analyticsService.getRecruiterSummary(currentUser(authentication), recruiterId, filterRequest)
        );
    }

    @GetMapping("/recruiter/me/jobs")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get per-job analytics for current recruiter",
            description = "Returns a list of JobAnalyticsResponse for each of the recruiter's jobs. Supports optional date filters.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Per-job analytics list returned"),
            @ApiResponse(responseCode = "403", description = "Only recruiters can access this endpoint"),
            @ApiResponse(responseCode = "503", description = "Dependent service unavailable")
    })
    public ResponseEntity<List<JobAnalyticsResponse>> getRecruiterJobsList(
            Authentication authentication,
            @Valid @ModelAttribute AnalyticsFilterRequest filterRequest
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        filterRequest.validate();
        return ResponseEntity.ok(
                analyticsService.getRecruiterJobAnalyticsList(currentUser, currentUser.userId(), filterRequest)
        );
    }

    @GetMapping("/jobs/{jobId}")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get analytics for a specific job",
            description = "Returns detailed analytics for a single job. Only the job's owner recruiter can access this.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Job analytics returned successfully"),
            @ApiResponse(responseCode = "403", description = "Not the job owner"),
            @ApiResponse(responseCode = "503", description = "Dependent service unavailable")
    })
    public ResponseEntity<JobAnalyticsResponse> getJobAnalytics(
            Authentication authentication,
            @PathVariable @Parameter(description = "Job ID") Long jobId,
            @Valid @ModelAttribute AnalyticsFilterRequest filterRequest
    ) {
        filterRequest.validate();
        return ResponseEntity.ok(
                analyticsService.getJobAnalytics(currentUser(authentication), jobId, filterRequest)
        );
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get platform-wide analytics",
            description = "Returns platform-wide analytics summary including total jobs, applications pipeline, top categories, and hiring metrics.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Platform analytics returned successfully"),
            @ApiResponse(responseCode = "403", description = "Only admins can access platform analytics"),
            @ApiResponse(responseCode = "503", description = "Dependent service unavailable")
    })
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
