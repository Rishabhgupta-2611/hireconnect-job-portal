package com.hireconnect.profile.controller;

import com.hireconnect.profile.config.AuthenticatedUser;
import com.hireconnect.profile.dto.CandidateProfileRequest;
import com.hireconnect.profile.dto.CandidateProfileResponse;
import com.hireconnect.profile.dto.ProfileBootstrapRequest;
import com.hireconnect.profile.dto.ProfileEnvelopeResponse;
import com.hireconnect.profile.dto.RecruiterProfileRequest;
import com.hireconnect.profile.dto.RecruiterProfileResponse;
import com.hireconnect.profile.dto.ResumeParseResponse;
import com.hireconnect.profile.dto.ResumeUploadResponse;
import com.hireconnect.profile.dto.SavedJobResponse;
import com.hireconnect.profile.service.ProfileService;
import com.hireconnect.profile.util.ResumeParser;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/profiles")
@RequiredArgsConstructor
public class ProfileResource {

    private final ProfileService profileService;
    private final ResumeParser resumeParser;

    @PostMapping
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    @Hidden
    public ResponseEntity<?> createOwnProfile(
            Authentication authentication,
            @Valid @RequestBody ProfileBootstrapRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        assertEmailMatchesPrincipal(currentUser, request.getEmail());

        if ("CANDIDATE".equalsIgnoreCase(currentUser.role())) {
            CandidateProfileResponse response = profileService.createCandidateProfile(currentUser.userId(), request.toCandidateRequest());
            return ResponseEntity.created(candidateLocation(response.getUserId())).body(response);
        }

        if ("RECRUITER".equalsIgnoreCase(currentUser.role())) {
            RecruiterProfileResponse response = profileService.createRecruiterProfile(currentUser.userId(), request.toRecruiterRequest());
            return ResponseEntity.created(recruiterLocation(response.getUserId())).body(response);
        }

        throw new AccessDeniedException("Only candidates and recruiters can create profiles");
    }

    @PostMapping("/candidates")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<CandidateProfileResponse> createCandidateProfile(
            Authentication authentication,
            @Valid @RequestBody CandidateProfileRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        assertEmailMatchesPrincipal(currentUser, request.getEmail());
        CandidateProfileResponse response = profileService.createCandidateProfile(currentUser.userId(), request);
        return ResponseEntity.created(candidateLocation(response.getUserId())).body(response);
    }

    @PostMapping("/recruiters")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<RecruiterProfileResponse> createRecruiterProfile(
            Authentication authentication,
            @Valid @RequestBody RecruiterProfileRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        assertEmailMatchesPrincipal(currentUser, request.getEmail());
        RecruiterProfileResponse response = profileService.createRecruiterProfile(currentUser.userId(), request);
        return ResponseEntity.created(recruiterLocation(response.getUserId())).body(response);
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    public ResponseEntity<ProfileEnvelopeResponse> getMyProfile(Authentication authentication) {
        AuthenticatedUser currentUser = currentUser(authentication);
        return ResponseEntity.ok(profileService.getOwnProfile(currentUser.userId()));
    }

    @GetMapping("/by-profile/{profileId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    @Hidden
    public ResponseEntity<ProfileEnvelopeResponse> getProfileByProfileId(@PathVariable UUID profileId) {
        return ResponseEntity.ok(profileService.getProfileByProfileId(profileId));
    }

    @GetMapping("/search")
    @PreAuthorize("hasRole('RECRUITER')")
    @Hidden
    public ResponseEntity<ProfileEnvelopeResponse> findProfile(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String mobile
    ) {
        return ResponseEntity.ok(profileService.findProfile(email, mobile));
    }

    @PostMapping("/resume")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<ResumeUploadResponse> uploadResume(
            Authentication authentication,
            @RequestParam("file") MultipartFile file
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        return ResponseEntity.ok(profileService.uploadResume(currentUser.userId(), file));
    }

    @PostMapping("/resume/parse")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<ResumeParseResponse> parseResume(
            @RequestParam(value = "resume", required = false) MultipartFile resume,
            @RequestParam(value = "file", required = false) MultipartFile file
    ) throws IOException {
        MultipartFile incoming = resume != null ? resume : file;
        if (incoming == null || incoming.isEmpty()) {
            throw new IllegalArgumentException("Resume file is required");
        }
        return ResponseEntity.ok(resumeParser.parse(incoming));
    }

    @GetMapping("/saved-jobs")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<List<SavedJobResponse>> getSavedJobs(Authentication authentication) {
        AuthenticatedUser currentUser = currentUser(authentication);
        return ResponseEntity.ok(profileService.getSavedJobs(currentUser.userId()));
    }

    @PostMapping("/saved-jobs/{jobId}")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<Void> saveJob(Authentication authentication, @PathVariable Long jobId) {
        AuthenticatedUser currentUser = currentUser(authentication);
        profileService.saveJob(currentUser.userId(), jobId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/saved-jobs/{jobId}")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<Void> unsaveJob(Authentication authentication, @PathVariable Long jobId) {
        AuthenticatedUser currentUser = currentUser(authentication);
        profileService.unsaveJob(currentUser.userId(), jobId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/candidates/{userId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    public ResponseEntity<CandidateProfileResponse> getCandidateProfile(@PathVariable UUID userId) {
        return ResponseEntity.ok(profileService.getCandidateProfile(userId));
    }

    @GetMapping("/candidates")
    @PreAuthorize("hasRole('RECRUITER')")
    @Hidden
    public ResponseEntity<List<CandidateProfileResponse>> getAllCandidateProfiles() {
        return ResponseEntity.ok(profileService.getAllCandidateProfiles());
    }

    @PutMapping("/candidates/{userId}")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<CandidateProfileResponse> updateCandidateProfile(
            Authentication authentication,
            @PathVariable UUID userId,
            @Valid @RequestBody CandidateProfileRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        assertOwnProfile(currentUser, userId);
        assertEmailMatchesPrincipal(currentUser, request.getEmail());
        return ResponseEntity.ok(profileService.updateCandidateProfile(userId, request));
    }

    @DeleteMapping("/candidates/{userId}")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<Void> deleteCandidateProfile(Authentication authentication, @PathVariable UUID userId) {
        AuthenticatedUser currentUser = currentUser(authentication);
        assertOwnProfile(currentUser, userId);
        profileService.deleteCandidateProfile(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/recruiters/{userId}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    public ResponseEntity<RecruiterProfileResponse> getRecruiterProfile(@PathVariable UUID userId) {
        return ResponseEntity.ok(profileService.getRecruiterProfile(userId));
    }

    @GetMapping("/recruiters")
    @PreAuthorize("hasRole('RECRUITER')")
    @Hidden
    public ResponseEntity<List<RecruiterProfileResponse>> getAllRecruiterProfiles() {
        return ResponseEntity.ok(profileService.getAllRecruiterProfiles());
    }

    @PutMapping("/recruiters/{userId}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<RecruiterProfileResponse> updateRecruiterProfile(
            Authentication authentication,
            @PathVariable UUID userId,
            @Valid @RequestBody RecruiterProfileRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        assertOwnProfile(currentUser, userId);
        assertEmailMatchesPrincipal(currentUser, request.getEmail());
        return ResponseEntity.ok(profileService.updateRecruiterProfile(userId, request));
    }

    @DeleteMapping("/recruiters/{userId}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<Void> deleteRecruiterProfile(Authentication authentication, @PathVariable UUID userId) {
        AuthenticatedUser currentUser = currentUser(authentication);
        assertOwnProfile(currentUser, userId);
        profileService.deleteRecruiterProfile(userId);
        return ResponseEntity.noContent().build();
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authenticated user context is missing");
        }
        return user;
    }

    private void assertOwnProfile(AuthenticatedUser currentUser, UUID targetUserId) {
        if (!currentUser.userId().equals(targetUserId)) {
            throw new AccessDeniedException("You can modify only your own profile");
        }
    }

    private void assertEmailMatchesPrincipal(AuthenticatedUser currentUser, String requestedEmail) {
        if (requestedEmail != null && !requestedEmail.equalsIgnoreCase(currentUser.email())) {
            throw new AccessDeniedException("Profile email must match the authenticated user email");
        }
    }

    private URI candidateLocation(UUID userId) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/profiles/candidates/{userId}")
                .buildAndExpand(userId)
                .toUri();
    }

    private URI recruiterLocation(UUID userId) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/profiles/recruiters/{userId}")
                .buildAndExpand(userId)
                .toUri();
    }
}
