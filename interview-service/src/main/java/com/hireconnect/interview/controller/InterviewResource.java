package com.hireconnect.interview.controller;

import com.hireconnect.interview.config.AuthenticatedUser;
import com.hireconnect.interview.dto.FeedbackUpdateRequest;
import com.hireconnect.interview.dto.InterviewRequest;
import com.hireconnect.interview.dto.InterviewResponse;
import com.hireconnect.interview.dto.RescheduleRequest;
import com.hireconnect.interview.dto.StatusUpdateRequest;
import com.hireconnect.interview.service.InterviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/interviews")
@RequiredArgsConstructor
@Validated
public class InterviewResource {

    private final InterviewService interviewService;

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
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

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<InterviewResponse>> getAllInterviews() {
        return ResponseEntity.ok(interviewService.getAllInterviews());
    }

    @GetMapping("/candidate/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<List<InterviewResponse>> getMyCandidateInterviews(Authentication authentication) {
        return ResponseEntity.ok(interviewService.getOwnCandidateInterviews(currentUser(authentication)));
    }

    @GetMapping("/candidate/{candidateId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'ADMIN')")
    public ResponseEntity<List<InterviewResponse>> getCandidateInterviews(
            Authentication authentication,
            @PathVariable UUID candidateId
    ) {
        return ResponseEntity.ok(interviewService.getCandidateInterviews(candidateId, currentUser(authentication)));
    }

    @GetMapping("/recruiter/me")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<List<InterviewResponse>> getMyRecruiterInterviews(Authentication authentication) {
        return ResponseEntity.ok(interviewService.getOwnRecruiterInterviews(currentUser(authentication)));
    }

    @GetMapping("/recruiter/{recruiterId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<List<InterviewResponse>> getRecruiterInterviews(
            Authentication authentication,
            @PathVariable UUID recruiterId
    ) {
        return ResponseEntity.ok(interviewService.getRecruiterInterviews(recruiterId, currentUser(authentication)));
    }

    @GetMapping("/{interviewId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public ResponseEntity<InterviewResponse> getInterviewById(
            Authentication authentication,
            @PathVariable UUID interviewId
    ) {
        return ResponseEntity.ok(interviewService.getInterviewById(interviewId, currentUser(authentication)));
    }

    @RequestMapping(path = "/{interviewId}/confirm", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<InterviewResponse> confirmInterview(
            Authentication authentication,
            @PathVariable UUID interviewId
    ) {
        return ResponseEntity.ok(interviewService.confirmInterview(interviewId, currentUser(authentication)));
    }

    @RequestMapping(path = "/{interviewId}/reschedule", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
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
    public ResponseEntity<InterviewResponse> cancelInterview(
            Authentication authentication,
            @PathVariable UUID interviewId
    ) {
        return ResponseEntity.ok(
                interviewService.cancelInterview(interviewId, currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{interviewId}/status", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<InterviewResponse> updateStatus(
            Authentication authentication,
            @PathVariable UUID interviewId,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ResponseEntity.ok(
                interviewService.updateStatus(interviewId, request.getStatus(), currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{interviewId}/feedback", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<InterviewResponse> updateFeedback(
            Authentication authentication,
            @PathVariable UUID interviewId,
            @Valid @RequestBody FeedbackUpdateRequest request
    ) {
        return ResponseEntity.ok(
                interviewService.updateFeedback(interviewId, request, currentUser(authentication))
        );
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authenticated user context is missing");
        }
        return user;
    }
}
