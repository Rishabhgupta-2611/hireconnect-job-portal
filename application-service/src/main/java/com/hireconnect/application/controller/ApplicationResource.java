package com.hireconnect.application.controller;

import com.hireconnect.application.config.AuthenticatedUser;
import com.hireconnect.application.dto.ApplicationRequest;
import com.hireconnect.application.dto.ApplicationResponse;
import com.hireconnect.application.dto.StatusUpdateRequest;
import com.hireconnect.application.enums.ApplicationStatus;
import com.hireconnect.application.service.ApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/applications")
@RequiredArgsConstructor
@Validated
@Tag(name = "Applications", description = "Job application submission, tracking, and management APIs")
public class ApplicationResource {

    private final ApplicationService applicationService;

    @PostMapping
    @PreAuthorize("hasRole('CANDIDATE')")
    @Operation(summary = "Submit application", description = "Candidate submits a new job application with resume and optional cover letter")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Application submitted successfully"),
            @ApiResponse(responseCode = "409", description = "Duplicate application for same job and candidate"),
            @ApiResponse(responseCode = "404", description = "Referenced job not found"),
            @ApiResponse(responseCode = "403", description = "Only candidates can submit applications")
    })
    public ResponseEntity<ApplicationResponse> submitApplication(
            Authentication authentication,
            @Valid @RequestBody @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(examples = @ExampleObject(value = """
                            {
                              "jobId": 1,
                              "coverLetter": "I am excited to apply for this role...",
                              "resumeUrl": "https://cdn.hireconnect.dev/resumes/candidate.pdf"
                            }
                            """))
            ) ApplicationRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        ApplicationResponse response = applicationService.submitApplication(currentUser, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{applicationId}")
                .buildAndExpand(response.getApplicationId())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get all applications (Admin)", description = "Admin retrieves all applications across the platform")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of all applications"),
            @ApiResponse(responseCode = "403", description = "Only admins can list all applications")
    })
    public ResponseEntity<List<ApplicationResponse>> getAllApplications() {
        return ResponseEntity.ok(applicationService.getAllApplications());
    }

    @GetMapping("/candidate/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    @Operation(summary = "Get own applications", description = "Candidate retrieves their own submitted applications")
    @ApiResponse(responseCode = "200", description = "List of candidate's applications")
    public ResponseEntity<List<ApplicationResponse>> getMyApplications(Authentication authentication) {
        return ResponseEntity.ok(applicationService.getOwnApplications(currentUser(authentication)));
    }

    @GetMapping("/candidate/{candidateId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'ADMIN')")
    @Operation(summary = "Get applications by candidate ID", description = "Candidate views own or admin views any candidate's applications")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of applications for the candidate"),
            @ApiResponse(responseCode = "403", description = "Candidates can only view their own data")
    })
    public ResponseEntity<List<ApplicationResponse>> getApplicationsByCandidate(
            Authentication authentication,
            @PathVariable @Parameter(description = "Candidate user ID") UUID candidateId
    ) {
        return ResponseEntity.ok(
                applicationService.getApplicationsByCandidate(candidateId, currentUser(authentication))
        );
    }

    @GetMapping("/job/{jobId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Operation(summary = "Get applications for a job", description = "Recruiter views applications for their job, optionally filtered by status")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of applications for the job"),
            @ApiResponse(responseCode = "403", description = "Recruiters can only access their own job's applications")
    })
    public ResponseEntity<List<ApplicationResponse>> getApplicationsByJob(
            Authentication authentication,
            @PathVariable @Parameter(description = "Job ID") Long jobId,
            @RequestParam(required = false) @Parameter(description = "Filter by application status") ApplicationStatus status
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        if (status != null) {
            return ResponseEntity.ok(
                    applicationService.getApplicationsByJobAndStatus(jobId, status, currentUser)
            );
        }
        return ResponseEntity.ok(
                applicationService.getApplicationsByJob(jobId, currentUser)
        );
    }

    @GetMapping("/recruiter/me")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get own recruiter applications", description = "Recruiter retrieves all applications across all their jobs, optionally filtered by status")
    @ApiResponse(responseCode = "200", description = "List of recruiter's applications")
    public ResponseEntity<List<ApplicationResponse>> getMyRecruiterApplications(
            Authentication authentication,
            @RequestParam(required = false) @Parameter(description = "Filter by application status") ApplicationStatus status
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        if (status != null) {
            return ResponseEntity.ok(
                    applicationService.getOwnRecruiterApplicationsByStatus(status, currentUser)
            );
        }
        return ResponseEntity.ok(applicationService.getOwnRecruiterApplications(currentUser));
    }

    @GetMapping("/status/{status}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get applications by status (Admin)", description = "Admin filters all applications by a specific status")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of applications with the given status"),
            @ApiResponse(responseCode = "403", description = "Only admins can filter globally by status")
    })
    public ResponseEntity<List<ApplicationResponse>> getApplicationsByStatus(
            @PathVariable @Parameter(description = "Application status to filter by") ApplicationStatus status
    ) {
        return ResponseEntity.ok(applicationService.getApplicationsByStatus(status));
    }

    @GetMapping("/job/{jobId}/count")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Operation(summary = "Count applications for a job", description = "Returns the total number of applications for a job posting")
    @ApiResponse(responseCode = "200", description = "Application count")
    public ResponseEntity<Long> countByJob(
            @PathVariable @Parameter(description = "Job ID") Long jobId
    ) {
        return ResponseEntity.ok(applicationService.countByJobId(jobId));
    }

    @GetMapping("/{applicationId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    @Operation(summary = "Get application by ID", description = "Retrieve a single application's details. Access is scoped to own data.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Application details"),
            @ApiResponse(responseCode = "404", description = "Application not found"),
            @ApiResponse(responseCode = "403", description = "Not authorized to access this application")
    })
    public ResponseEntity<ApplicationResponse> getApplicationById(
            Authentication authentication,
            @PathVariable @Parameter(description = "Application UUID") UUID applicationId
    ) {
        return ResponseEntity.ok(
                applicationService.getApplicationById(applicationId, currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{applicationId}/status", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Operation(summary = "Update application status", description = "Recruiter updates application through the hiring pipeline: SHORTLISTED, INTERVIEW_SCHEDULED, OFFERED, REJECTED")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated successfully"),
            @ApiResponse(responseCode = "409", description = "Invalid status transition"),
            @ApiResponse(responseCode = "403", description = "Only the job's recruiter or admin can update status")
    })
    public ResponseEntity<ApplicationResponse> updateStatus(
            Authentication authentication,
            @PathVariable @Parameter(description = "Application UUID") UUID applicationId,
            @Valid @RequestBody @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(examples = @ExampleObject(value = """
                            { "status": "SHORTLISTED" }
                            """))
            ) StatusUpdateRequest request
    ) {
        return ResponseEntity.ok(
                applicationService.updateStatus(applicationId, request.getStatus(), currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{applicationId}/withdraw", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('CANDIDATE')")
    @Operation(summary = "Withdraw application", description = "Candidate withdraws their own application before a terminal decision is made")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Application withdrawn"),
            @ApiResponse(responseCode = "409", description = "Cannot withdraw a terminal application"),
            @ApiResponse(responseCode = "403", description = "Only the owning candidate can withdraw")
    })
    public ResponseEntity<ApplicationResponse> withdrawApplication(
            Authentication authentication,
            @PathVariable @Parameter(description = "Application UUID") UUID applicationId
    ) {
        return ResponseEntity.ok(
                applicationService.withdrawApplication(applicationId, currentUser(authentication))
        );
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authenticated user context is missing");
        }
        return user;
    }
}
