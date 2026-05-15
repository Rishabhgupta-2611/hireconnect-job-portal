package com.hireconnect.job.controller;

import com.hireconnect.job.config.AuthenticatedUser;
import com.hireconnect.job.dto.JobRequest;
import com.hireconnect.job.dto.JobResponse;
import com.hireconnect.job.dto.JobSearchRequest;
import com.hireconnect.job.dto.PagedJobResponse;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.service.JobService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
@Validated
@Tag(name = "Job Management", description = "APIs for managing job postings — create, browse, search, filter, update, status management")
public class JobResource {

    private final JobService jobService;

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Create a new job posting", description = "Recruiter creates a new job. The postedBy field is auto-populated from the JWT token. Subscription limits are enforced — the recruiter's plan must allow additional job postings.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Job created successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "403", description = "Only recruiters can create jobs, or subscription plan limit reached"),
            @ApiResponse(responseCode = "503", description = "Subscription service unavailable — try again later")
    })
    public ResponseEntity<JobResponse> createJob(
            Authentication authentication,
            @Valid @RequestBody JobRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        JobResponse response = jobService.createJob(currentUser.userId(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{jobId}")
                .buildAndExpand(response.getJobId())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @Operation(summary = "Browse / search / filter jobs", description = "Public endpoint for browsing OPEN jobs. Authenticated recruiters can filter their own non-open jobs. Supports pagination and sorting.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Jobs fetched successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid filter parameters")
    })
    public ResponseEntity<PagedJobResponse> findJobs(
            @Valid JobSearchRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(jobService.findJobs(request, currentUserIfPresent(authentication)));
    }

    @GetMapping("/search")
    @Operation(summary = "Search jobs (alias)", description = "Alias for GET /api/v1/jobs with the same filter/pagination support.")
    public ResponseEntity<PagedJobResponse> searchJobs(
            @Valid JobSearchRequest request,
            Authentication authentication
    ) {
        return findJobs(request, authentication);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get my posted jobs", description = "Recruiter fetches their own job postings with optional status filter.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recruiter jobs fetched"),
            @ApiResponse(responseCode = "403", description = "Only recruiters can access this endpoint")
    })
    public ResponseEntity<PagedJobResponse> getMyJobs(
            Authentication authentication,
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) @Parameter(description = "Page number (0-indexed)") Integer page,
            @RequestParam(required = false) @Parameter(description = "Page size") Integer size
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        JobSearchRequest request = new JobSearchRequest();
        request.setPostedBy(currentUser.userId());
        request.setStatus(status);
        request.setPage(page);
        request.setSize(size);
        return ResponseEntity.ok(jobService.findJobs(request, currentUser));
    }

    @GetMapping("/{jobId}")
    @Operation(summary = "Get job details by ID", description = "Public: view OPEN job details (increments view count). Recruiter/Admin: view own non-open jobs.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Job details fetched"),
            @ApiResponse(responseCode = "404", description = "Job not found"),
            @ApiResponse(responseCode = "403", description = "Access denied for non-open job")
    })
    public ResponseEntity<JobResponse> getJobById(@PathVariable Long jobId, Authentication authentication) {
        return ResponseEntity.ok(jobService.getJobById(jobId, currentUserIfPresent(authentication)));
    }

    @GetMapping("/category/{category}")
    @Hidden
    public ResponseEntity<PagedJobResponse> getJobsByCategory(
            @PathVariable String category,
            Authentication authentication
    ) {
        JobSearchRequest request = new JobSearchRequest();
        request.setCategory(category);
        return ResponseEntity.ok(jobService.findJobs(request, currentUserIfPresent(authentication)));
    }

    @GetMapping("/location/{location}")
    @Hidden
    public ResponseEntity<PagedJobResponse> getJobsByLocation(
            @PathVariable String location,
            Authentication authentication
    ) {
        JobSearchRequest request = new JobSearchRequest();
        request.setLocation(location);
        return ResponseEntity.ok(jobService.findJobs(request, currentUserIfPresent(authentication)));
    }

    @GetMapping("/recruiter/{recruiterId}")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get recruiter's jobs by recruiter ID", description = "Recruiter fetches their own jobs by recruiter ID. Supports optional status filter.")
    public ResponseEntity<PagedJobResponse> getJobsByRecruiter(
            Authentication authentication,
            @PathVariable UUID recruiterId,
            @RequestParam(required = false) JobStatus status
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        assertOwnRecruiter(currentUser, recruiterId);
        JobSearchRequest request = new JobSearchRequest();
        request.setPostedBy(recruiterId);
        request.setStatus(status);
        return ResponseEntity.ok(jobService.findJobs(request, currentUser));
    }

    @PutMapping("/{jobId}")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Update a job posting", description = "Recruiter updates one of their own jobs.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Job updated"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "403", description = "Not the job owner"),
            @ApiResponse(responseCode = "404", description = "Job not found")
    })
    public ResponseEntity<JobResponse> updateJob(
            Authentication authentication,
            @PathVariable Long jobId,
            @Valid @RequestBody JobRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        return ResponseEntity.ok(jobService.updateJob(jobId, currentUser.userId(), request));
    }

    @PatchMapping("/{jobId}/status")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Operation(summary = "Change job status", description = "Change the status of a job. Valid transitions: OPEN→PAUSED, OPEN→CLOSED, PAUSED→OPEN, PAUSED→CLOSED.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status changed"),
            @ApiResponse(responseCode = "400", description = "Invalid status transition"),
            @ApiResponse(responseCode = "403", description = "Not the job owner or admin"),
            @ApiResponse(responseCode = "404", description = "Job not found")
    })
    public ResponseEntity<JobResponse> changeJobStatus(
            Authentication authentication,
            @PathVariable Long jobId,
            @RequestParam @Parameter(description = "Target status: OPEN, PAUSED, CLOSED") JobStatus status
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        return ResponseEntity.ok(jobService.changeStatus(jobId, currentUser, status));
    }

    @DeleteMapping("/{jobId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Operation(summary = "Soft-delete a job", description = "Soft-deletes a job (sets status to DELETED). The job becomes invisible to all users.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Job deleted"),
            @ApiResponse(responseCode = "403", description = "Not the job owner or admin"),
            @ApiResponse(responseCode = "404", description = "Job not found")
    })
    public ResponseEntity<Void> deleteJob(Authentication authentication, @PathVariable Long jobId) {
        AuthenticatedUser currentUser = currentUser(authentication);
        jobService.deleteJob(jobId, currentUser);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{jobId}/views")
    @PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
    @Hidden
    public ResponseEntity<Long> getJobViewCount(@PathVariable Long jobId, Authentication authentication) {
        return ResponseEntity.ok(jobService.getJobViewCount(jobId, currentUser(authentication)));
    }

    @GetMapping("/recruiter/{recruiterId}/count")
    @PreAuthorize("hasRole('RECRUITER')")
    @Hidden
    public ResponseEntity<Long> getRecruiterJobCount(Authentication authentication, @PathVariable UUID recruiterId) {
        assertOwnRecruiter(currentUser(authentication), recruiterId);
        return ResponseEntity.ok(jobService.getRecruiterJobCount(recruiterId));
    }

    @GetMapping("/categories/top")
    @Hidden
    public ResponseEntity<Map<String, Long>> getTopCategories() {
        return ResponseEntity.ok(jobService.getTopCategories());
    }

    @GetMapping("/recruiter/{recruiterId}/active/count")
    @PreAuthorize("hasRole('RECRUITER')")
    @Hidden
    public ResponseEntity<Long> getActiveJobCount(Authentication authentication, @PathVariable UUID recruiterId) {
        assertOwnRecruiter(currentUser(authentication), recruiterId);
        return ResponseEntity.ok(jobService.getRecruiterJobCountByStatus(recruiterId, JobStatus.OPEN));
    }

    @GetMapping("/recruiter/{recruiterId}/closed/count")
    @PreAuthorize("hasRole('RECRUITER')")
    @Hidden
    public ResponseEntity<Long> getClosedJobCount(Authentication authentication, @PathVariable UUID recruiterId) {
        assertOwnRecruiter(currentUser(authentication), recruiterId);
        return ResponseEntity.ok(jobService.getRecruiterJobCountByStatus(recruiterId, JobStatus.CLOSED));
    }

    // ── Internal endpoints for inter-service analytics calls ──

    @GetMapping("/internal/recruiter/{recruiterId}")
    @Hidden
    public ResponseEntity<List<JobResponse>> getRecruiterJobsInternal(@PathVariable UUID recruiterId) {
        return ResponseEntity.ok(jobService.getAllJobsByRecruiter(recruiterId));
    }

    @GetMapping("/internal/all")
    @Hidden
    public ResponseEntity<List<JobResponse>> getAllJobsInternal() {
        return ResponseEntity.ok(jobService.getAllNonDeletedJobs());
    }

    @GetMapping("/internal/{jobId}")
    @Hidden
    public ResponseEntity<JobResponse> getJobByIdInternal(@PathVariable Long jobId) {
        return ResponseEntity.ok(jobService.getJobById(jobId, null));
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authenticated user context is missing");
        }
        return user;
    }

    private AuthenticatedUser currentUserIfPresent(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            return null;
        }
        return user;
    }

    private void assertOwnRecruiter(AuthenticatedUser currentUser, UUID recruiterId) {
        if (!currentUser.userId().equals(recruiterId)) {
            throw new AccessDeniedException("You can access only your own recruiter job data");
        }
    }
}
