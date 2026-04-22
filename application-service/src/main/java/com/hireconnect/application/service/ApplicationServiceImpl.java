package com.hireconnect.application.service;

import com.hireconnect.application.client.JobServiceClient;
import com.hireconnect.application.config.AuthenticatedUser;
import com.hireconnect.application.dto.ApplicationRequest;
import com.hireconnect.application.dto.ApplicationResponse;
import com.hireconnect.application.entity.Application;
import com.hireconnect.application.enums.ApplicationStatus;
import com.hireconnect.application.exception.ApplicationNotFoundException;
import com.hireconnect.application.exception.DuplicateApplicationException;
import com.hireconnect.application.exception.InvalidApplicationStateException;
import com.hireconnect.application.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ApplicationServiceImpl implements ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final JobServiceClient jobServiceClient;

    @Override
    @Transactional
    public ApplicationResponse submitApplication(AuthenticatedUser currentUser, ApplicationRequest request) {
        ensureCandidate(currentUser);

        if (applicationRepository.existsByJobIdAndCandidateId(request.getJobId(), currentUser.userId())) {
            throw new DuplicateApplicationException("Candidate has already applied to this job");
        }

        UUID recruiterId = jobServiceClient.getRecruiterIdByJobId(request.getJobId());

        Application application = Application.builder()
                .jobId(request.getJobId())
                .candidateId(currentUser.userId())
                .recruiterId(recruiterId)
                .coverLetter(normalizeOptional(request.getCoverLetter()))
                .resumeUrl(request.getResumeUrl().trim())
                .status(ApplicationStatus.APPLIED)
                .build();

        try {
            return toResponse(applicationRepository.save(application));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateApplicationException("Candidate has already applied to this job");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getAllApplications() {
        return applicationRepository.findAllByOrderByAppliedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationResponse getApplicationById(UUID applicationId, AuthenticatedUser currentUser) {
        Application application = getApplication(applicationId);
        assertCanAccess(currentUser, application);
        return toResponse(application);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getOwnApplications(AuthenticatedUser currentUser) {
        ensureCandidate(currentUser);
        return applicationRepository.findAllByCandidateIdOrderByAppliedAtDesc(currentUser.userId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getApplicationsByCandidate(UUID candidateId, AuthenticatedUser currentUser) {
        if (!isAdmin(currentUser)) {
            ensureCandidate(currentUser);
            assertOwnCandidate(currentUser, candidateId);
        }

        return applicationRepository.findAllByCandidateIdOrderByAppliedAtDesc(candidateId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getApplicationsByJob(Long jobId, AuthenticatedUser currentUser) {
        if (!isAdmin(currentUser)) {
            ensureRecruiter(currentUser);
            UUID recruiterId = jobServiceClient.getRecruiterIdByJobId(jobId);
            assertOwnRecruiter(currentUser, recruiterId);
        }

        return applicationRepository.findAllByJobIdOrderByAppliedAtDesc(jobId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ApplicationResponse updateStatus(
            UUID applicationId,
            ApplicationStatus newStatus,
            AuthenticatedUser currentUser
    ) {
        Application application = getApplication(applicationId);

        if (!isAdmin(currentUser)) {
            ensureRecruiter(currentUser);
            assertOwnRecruiter(currentUser, application.getRecruiterId());
        }

        if (newStatus == ApplicationStatus.APPLIED || newStatus == ApplicationStatus.WITHDRAWN) {
            throw new InvalidApplicationStateException("Recruiters can update applications only to hiring pipeline states");
        }

        if (application.getStatus() == newStatus) {
            return toResponse(application);
        }

        assertValidTransition(application.getStatus(), newStatus);
        application.setStatus(newStatus);
        return toResponse(applicationRepository.save(application));
    }

    @Override
    @Transactional
    public ApplicationResponse withdrawApplication(UUID applicationId, AuthenticatedUser currentUser) {
        ensureCandidate(currentUser);

        Application application = getApplication(applicationId);
        assertOwnCandidate(currentUser, application.getCandidateId());

        if (application.getStatus() == ApplicationStatus.WITHDRAWN) {
            return toResponse(application);
        }

        if (application.getStatus().isTerminal()) {
            throw new InvalidApplicationStateException(
                    "Application cannot be withdrawn after it reaches a final decision"
            );
        }

        application.setStatus(ApplicationStatus.WITHDRAWN);
        return toResponse(applicationRepository.save(application));
    }

    private Application getApplication(UUID applicationId) {
        return applicationRepository.findById(applicationId)
                .orElseThrow(() ->
                        new ApplicationNotFoundException("Application not found with id: " + applicationId));
    }

    private void assertCanAccess(AuthenticatedUser currentUser, Application application) {
        if (isAdmin(currentUser)) {
            return;
        }

        if (isCandidate(currentUser) && currentUser.userId().equals(application.getCandidateId())) {
            return;
        }

        if (isRecruiter(currentUser) && currentUser.userId().equals(application.getRecruiterId())) {
            return;
        }

        throw new AccessDeniedException("You are not allowed to access this application");
    }

    private void assertOwnCandidate(AuthenticatedUser currentUser, UUID candidateId) {
        if (!currentUser.userId().equals(candidateId)) {
            throw new AccessDeniedException("You can access only your own application data");
        }
    }

    private void assertOwnRecruiter(AuthenticatedUser currentUser, UUID recruiterId) {
        if (!currentUser.userId().equals(recruiterId)) {
            throw new AccessDeniedException("You can access only applications for your own jobs");
        }
    }

    private void assertValidTransition(ApplicationStatus currentStatus, ApplicationStatus newStatus) {
        if (!currentStatus.canTransitionTo(newStatus)) {
            throw new InvalidApplicationStateException(
                    "Invalid status transition from " + currentStatus + " to " + newStatus
            );
        }
    }

    private void ensureCandidate(AuthenticatedUser currentUser) {
        if (!isCandidate(currentUser)) {
            throw new AccessDeniedException("Candidate role is required for this action");
        }
    }

    private void ensureRecruiter(AuthenticatedUser currentUser) {
        if (!isRecruiter(currentUser)) {
            throw new AccessDeniedException("Recruiter role is required for this action");
        }
    }

    private boolean isCandidate(AuthenticatedUser currentUser) {
        return "CANDIDATE".equalsIgnoreCase(currentUser.role());
    }

    private boolean isRecruiter(AuthenticatedUser currentUser) {
        return "RECRUITER".equalsIgnoreCase(currentUser.role());
    }

    private boolean isAdmin(AuthenticatedUser currentUser) {
        return "ADMIN".equalsIgnoreCase(currentUser.role());
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private ApplicationResponse toResponse(Application application) {
        return ApplicationResponse.builder()
                .applicationId(application.getApplicationId())
                .jobId(application.getJobId())
                .candidateId(application.getCandidateId())
                .recruiterId(application.getRecruiterId())
                .appliedAt(application.getAppliedAt())
                .updatedAt(application.getUpdatedAt())
                .status(application.getStatus())
                .coverLetter(application.getCoverLetter())
                .resumeUrl(application.getResumeUrl())
                .build();
    }
}
