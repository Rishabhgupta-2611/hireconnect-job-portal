package com.hireconnect.job.controller;

import com.hireconnect.job.config.AuthenticatedUser;
import com.hireconnect.job.dto.JobRequest;
import com.hireconnect.job.dto.JobResponse;
import com.hireconnect.job.dto.JobSearchRequest;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.service.JobService;
import io.swagger.v3.oas.annotations.Hidden;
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
public class JobResource {

    private final JobService jobService;

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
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
    public ResponseEntity<List<JobResponse>> findJobs(
            @Valid JobSearchRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(jobService.findJobs(request, currentUserIfPresent(authentication)));
    }

    @GetMapping("/search")
    public ResponseEntity<List<JobResponse>> searchJobs(
            @Valid JobSearchRequest request,
            Authentication authentication
    ) {
        return findJobs(request, authentication);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<List<JobResponse>> getMyJobs(
            Authentication authentication,
            @RequestParam(required = false) JobStatus status
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        JobSearchRequest request = new JobSearchRequest();
        request.setPostedBy(currentUser.userId());
        request.setStatus(status);
        return ResponseEntity.ok(jobService.findJobs(request, currentUser));
    }

    @GetMapping("/{jobId}")
    public ResponseEntity<JobResponse> getJobById(@PathVariable Long jobId, Authentication authentication) {
        return ResponseEntity.ok(jobService.getJobById(jobId, currentUserIfPresent(authentication)));
    }

    @GetMapping("/category/{category}")
    @Hidden
    public ResponseEntity<List<JobResponse>> getJobsByCategory(
            @PathVariable String category,
            Authentication authentication
    ) {
        JobSearchRequest request = new JobSearchRequest();
        request.setCategory(category);
        return ResponseEntity.ok(jobService.findJobs(request, currentUserIfPresent(authentication)));
    }

    @GetMapping("/location/{location}")
    @Hidden
    public ResponseEntity<List<JobResponse>> getJobsByLocation(
            @PathVariable String location,
            Authentication authentication
    ) {
        JobSearchRequest request = new JobSearchRequest();
        request.setLocation(location);
        return ResponseEntity.ok(jobService.findJobs(request, currentUserIfPresent(authentication)));
    }

    @GetMapping("/recruiter/{recruiterId}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<List<JobResponse>> getJobsByRecruiter(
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
    public ResponseEntity<JobResponse> updateJob(
            Authentication authentication,
            @PathVariable Long jobId,
            @Valid @RequestBody JobRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        return ResponseEntity.ok(jobService.updateJob(jobId, currentUser.userId(), request));
    }

    @PatchMapping("/{jobId}/status")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<JobResponse> changeJobStatus(
            Authentication authentication,
            @PathVariable Long jobId,
            @RequestParam JobStatus status
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        return ResponseEntity.ok(jobService.changeStatus(jobId, currentUser.userId(), status));
    }

    @DeleteMapping("/{jobId}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<Void> deleteJob(Authentication authentication, @PathVariable Long jobId) {
        AuthenticatedUser currentUser = currentUser(authentication);
        jobService.deleteJob(jobId, currentUser.userId());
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
