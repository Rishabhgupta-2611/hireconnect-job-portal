package com.hireconnect.interview.controller;

import com.hireconnect.interview.config.AuthenticatedUser;
import com.hireconnect.interview.dto.FeedbackUpdateRequest;
import com.hireconnect.interview.dto.InterviewRequest;
import com.hireconnect.interview.dto.InterviewResponse;
import com.hireconnect.interview.dto.RescheduleRequest;
import com.hireconnect.interview.enums.InterviewStatus;
import com.hireconnect.interview.service.InterviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/interviews")
@RequiredArgsConstructor
@Validated
@Tag(name = "Interview Service", description = "Interview scheduling, lifecycle tracking, candidate confirmation, and recruiter feedback APIs")
public class InterviewResource {

    private final InterviewService interviewService;

    // ─── Recruiter endpoints ───────────────────────────────────────────

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Schedule a new interview", description = "Recruiter schedules an interview for a shortlisted application. Requires RECRUITER role.")
    @ApiResponse(responseCode = "201", description = "Interview scheduled successfully")
    @ApiResponse(responseCode = "400", description = "Invalid request body")
    @ApiResponse(responseCode = "409", description = "Active interview already exists for this application")
    public ResponseEntity<InterviewResponse> scheduleInterview(
            Authentication authentication,
            @Valid @RequestBody InterviewRequest request
    ) {
        InterviewResponse response = interviewService.scheduleInterview(currentUser(authentication), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{interviewId}")
                .buildAndExpand(response.getInterviewId())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @RequestMapping(path = "/{interviewId}/reschedule", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    @Operation(summary = "Reschedule an interview", description = "Candidate or recruiter can reschedule an interview. Requires CANDIDATE or RECRUITER role.")
    @ApiResponse(responseCode = "200", description = "Interview rescheduled successfully")
    @ApiResponse(responseCode = "409", description = "Invalid status transition")
    public ResponseEntity<InterviewResponse> rescheduleInterview(
            Authentication authentication,
            @PathVariable UUID interviewId,
            @Valid @RequestBody RescheduleRequest request
    ) {
        return ResponseEntity.ok(
                interviewService.rescheduleInterview(interviewId, request, currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{interviewId}/cancel", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    @Operation(summary = "Cancel an interview", description = "Candidate or recruiter can cancel an interview. Requires CANDIDATE or RECRUITER role.")
    @ApiResponse(responseCode = "200", description = "Interview cancelled")
    @ApiResponse(responseCode = "409", description = "Invalid status transition")
    public ResponseEntity<InterviewResponse> cancelInterview(
            Authentication authentication,
            @PathVariable UUID interviewId
    ) {
        return ResponseEntity.ok(
                interviewService.cancelInterview(interviewId, currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{interviewId}/complete", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Mark interview as completed", description = "Recruiter marks a confirmed interview as completed. Requires RECRUITER role.")
    @ApiResponse(responseCode = "200", description = "Interview marked completed")
    @ApiResponse(responseCode = "409", description = "Invalid status transition (must be CONFIRMED first)")
    public ResponseEntity<InterviewResponse> completeInterview(
            Authentication authentication,
            @PathVariable UUID interviewId
    ) {
        return ResponseEntity.ok(
                interviewService.completeInterview(interviewId, currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{interviewId}/feedback", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Add or update feedback", description = "Recruiter adds/updates feedback for a completed interview. Requires RECRUITER role.")
    @ApiResponse(responseCode = "200", description = "Feedback updated successfully")
    @ApiResponse(responseCode = "409", description = "Interview must be COMPLETED to add feedback")
    public ResponseEntity<InterviewResponse> updateFeedback(
            Authentication authentication,
            @PathVariable UUID interviewId,
            @Valid @RequestBody FeedbackUpdateRequest request
    ) {
        return ResponseEntity.ok(
                interviewService.updateFeedback(interviewId, request, currentUser(authentication))
        );
    }

    @GetMapping("/recruiter/me")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get my recruiter interviews", description = "Recruiter views all interviews they manage. Requires RECRUITER role.")
    public ResponseEntity<List<InterviewResponse>> getMyRecruiterInterviews(Authentication authentication) {
        return ResponseEntity.ok(interviewService.getOwnRecruiterInterviews(currentUser(authentication)));
    }

    @GetMapping("/application/{applicationId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Operation(summary = "Get interviews by application", description = "Recruiter or admin views interviews for a specific application.")
    public ResponseEntity<List<InterviewResponse>> getByApplicationId(
            Authentication authentication,
            @PathVariable UUID applicationId
    ) {
        return ResponseEntity.ok(interviewService.getByApplicationId(applicationId, currentUser(authentication)));
    }

    // ─── Candidate endpoints ───────────────────────────────────────────

    @GetMapping("/candidate/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    @Operation(summary = "Get my candidate interviews", description = "Candidate views all their own interviews. Requires CANDIDATE role.")
    public ResponseEntity<List<InterviewResponse>> getMyCandidateInterviews(Authentication authentication) {
        return ResponseEntity.ok(interviewService.getOwnCandidateInterviews(currentUser(authentication)));
    }

    @RequestMapping(path = "/{interviewId}/confirm", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('CANDIDATE')")
    @Operation(summary = "Confirm an interview", description = "Candidate confirms a scheduled/rescheduled interview. Requires CANDIDATE role.")
    @ApiResponse(responseCode = "200", description = "Interview confirmed")
    @ApiResponse(responseCode = "409", description = "Invalid status transition")
    public ResponseEntity<InterviewResponse> confirmInterview(
            Authentication authentication,
            @PathVariable UUID interviewId
    ) {
        return ResponseEntity.ok(interviewService.confirmInterview(interviewId, currentUser(authentication)));
    }

    // ─── Admin endpoints ───────────────────────────────────────────────

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get all interviews (Admin)", description = "Admin views all interviews in the system. Requires ADMIN role.")
    public ResponseEntity<List<InterviewResponse>> getAllInterviewsForAdmin() {
        return ResponseEntity.ok(interviewService.getAllInterviewsForAdmin());
    }

    @GetMapping("/status/{status}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Filter interviews by status (Admin)", description = "Admin filters interviews by status. Requires ADMIN role.")
    public ResponseEntity<List<InterviewResponse>> getByStatus(
            @PathVariable @Parameter(description = "Interview status: SCHEDULED, CONFIRMED, RESCHEDULED, COMPLETED, CANCELLED") InterviewStatus status
    ) {
        return ResponseEntity.ok(interviewService.getByStatus(status));
    }

    @GetMapping("/range")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Filter interviews by date range (Admin)", description = "Admin filters interviews by scheduledAt date range. Requires ADMIN role.")
    public ResponseEntity<List<InterviewResponse>> getByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end
    ) {
        return ResponseEntity.ok(interviewService.getByDateRange(start, end));
    }

    // ─── Common endpoints ──────────────────────────────────────────────

    @GetMapping("/{interviewId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    @Operation(summary = "Get interview by ID", description = "Any authenticated user can view an interview they are part of. Admins can view any interview.")
    public ResponseEntity<InterviewResponse> getInterviewById(
            Authentication authentication,
            @PathVariable UUID interviewId
    ) {
        return ResponseEntity.ok(interviewService.getInterviewById(interviewId, currentUser(authentication)));
    }

    @GetMapping("/candidate/{candidateId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'ADMIN')")
    @Operation(summary = "Get interviews by candidate ID", description = "Candidate views own interviews, admin can view any candidate's interviews.")
    public ResponseEntity<List<InterviewResponse>> getCandidateInterviews(
            Authentication authentication,
            @PathVariable UUID candidateId
    ) {
        return ResponseEntity.ok(interviewService.getCandidateInterviews(candidateId, currentUser(authentication)));
    }

    @GetMapping("/recruiter/{recruiterId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Operation(summary = "Get interviews by recruiter ID", description = "Recruiter views own interviews, admin can view any recruiter's interviews.")
    public ResponseEntity<List<InterviewResponse>> getRecruiterInterviews(
            Authentication authentication,
            @PathVariable UUID recruiterId
    ) {
        return ResponseEntity.ok(interviewService.getRecruiterInterviews(recruiterId, currentUser(authentication)));
    }

    // ─── Helper ────────────────────────────────────────────────────────

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authenticated user context is missing");
        }
        return user;
    }
}
