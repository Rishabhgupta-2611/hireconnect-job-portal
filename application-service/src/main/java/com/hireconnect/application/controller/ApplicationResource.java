package com.hireconnect.application.controller;

import com.hireconnect.application.config.AuthenticatedUser;
import com.hireconnect.application.dto.ApplicationRequest;
import com.hireconnect.application.dto.ApplicationResponse;
import com.hireconnect.application.dto.StatusUpdateRequest;
import com.hireconnect.application.service.ApplicationService;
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
@RequestMapping("/applications")
@RequiredArgsConstructor
@Validated
public class ApplicationResource {

    private final ApplicationService applicationService;

    @PostMapping
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<ApplicationResponse> submitApplication(
            Authentication authentication,
            @Valid @RequestBody ApplicationRequest request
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
    public ResponseEntity<List<ApplicationResponse>> getAllApplications() {
        return ResponseEntity.ok(applicationService.getAllApplications());
    }

    @GetMapping({"/me", "/candidate/me"})
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<List<ApplicationResponse>> getMyApplications(Authentication authentication) {
        return ResponseEntity.ok(applicationService.getOwnApplications(currentUser(authentication)));
    }

    @GetMapping("/candidate/{candidateId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'ADMIN')")
    public ResponseEntity<List<ApplicationResponse>> getApplicationsByCandidate(
            Authentication authentication,
            @PathVariable UUID candidateId
    ) {
        return ResponseEntity.ok(
                applicationService.getApplicationsByCandidate(candidateId, currentUser(authentication))
        );
    }

    @GetMapping("/job/{jobId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<List<ApplicationResponse>> getApplicationsByJob(
            Authentication authentication,
            @PathVariable Long jobId
    ) {
        return ResponseEntity.ok(
                applicationService.getApplicationsByJob(jobId, currentUser(authentication))
        );
    }

    @GetMapping("/{applicationId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public ResponseEntity<ApplicationResponse> getApplicationById(
            Authentication authentication,
            @PathVariable UUID applicationId
    ) {
        return ResponseEntity.ok(
                applicationService.getApplicationById(applicationId, currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{applicationId}/status", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<ApplicationResponse> updateStatus(
            Authentication authentication,
            @PathVariable UUID applicationId,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ResponseEntity.ok(
                applicationService.updateStatus(applicationId, request.getStatus(), currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{applicationId}/withdraw", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<ApplicationResponse> withdrawApplication(
            Authentication authentication,
            @PathVariable UUID applicationId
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
