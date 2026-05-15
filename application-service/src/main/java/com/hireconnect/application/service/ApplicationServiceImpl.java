package com.hireconnect.application.service;

import com.hireconnect.application.client.JobServiceClient;
import com.hireconnect.application.client.ProfileServiceClient;
import com.hireconnect.application.config.AuthenticatedUser;
import com.hireconnect.application.config.RabbitMQConfig;
import com.hireconnect.application.dto.ApplicationRequest;
import com.hireconnect.application.dto.ApplicationResponse;
import com.hireconnect.application.entity.Application;
import com.hireconnect.application.enums.ApplicationStatus;
import com.hireconnect.application.event.ApplicationNotificationEvent;
import com.hireconnect.application.exception.ApplicationNotFoundException;
import com.hireconnect.application.exception.DuplicateApplicationException;
import com.hireconnect.application.exception.InvalidApplicationStateException;
import com.hireconnect.application.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ApplicationServiceImpl implements ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final JobServiceClient jobServiceClient;
    private final ProfileServiceClient profileServiceClient;
    private final RabbitTemplate rabbitTemplate;

    @Override
    @Transactional
    public ApplicationResponse submitApplication(AuthenticatedUser currentUser, ApplicationRequest request) {
        ensureCandidate(currentUser);

        if (applicationRepository.existsByJobIdAndCandidateId(request.getJobId(), currentUser.userId())) {
            throw new DuplicateApplicationException("Candidate has already applied to this job");
        }

        // Resolve resume URL: prefer explicit request value, fall back to candidate profile
        String resumeUrl = resolveResumeUrl(request.getResumeUrl(), currentUser.userId());

        UUID recruiterId = jobServiceClient.getRecruiterIdByJobId(request.getJobId());

        Application application = Application.builder()
                .jobId(request.getJobId())
                .candidateId(currentUser.userId())
                .recruiterId(recruiterId)
                .coverLetter(normalizeOptional(request.getCoverLetter()))
                .resumeUrl(resumeUrl)
                .status(ApplicationStatus.APPLIED)
                .build();

        try {
            Application saved = applicationRepository.save(application);
            publishEvent(saved, "application.submitted", "New application submitted");
            return toResponse(saved);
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
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getApplicationsByJobAndStatus(Long jobId, ApplicationStatus status, AuthenticatedUser currentUser) {
        if (!isAdmin(currentUser)) {
            ensureRecruiter(currentUser);
            UUID recruiterId = jobServiceClient.getRecruiterIdByJobId(jobId);
            assertOwnRecruiter(currentUser, recruiterId);
        }

        return applicationRepository.findAllByJobIdAndStatusOrderByAppliedAtDesc(jobId, status)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getOwnRecruiterApplications(AuthenticatedUser currentUser) {
        ensureRecruiter(currentUser);
        return applicationRepository.findAllByRecruiterIdOrderByAppliedAtDesc(currentUser.userId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getOwnRecruiterApplicationsByStatus(ApplicationStatus status, AuthenticatedUser currentUser) {
        ensureRecruiter(currentUser);
        return applicationRepository.findAllByRecruiterIdAndStatusOrderByAppliedAtDesc(currentUser.userId(), status)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getApplicationsByStatus(ApplicationStatus status) {
        return applicationRepository.findAllByStatusOrderByAppliedAtDesc(status)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long countByJobId(Long jobId) {
        return applicationRepository.countByJobId(jobId);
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
        Application saved = applicationRepository.save(application);
        publishEvent(saved, "application.status.updated", "Application status updated to " + newStatus);
        return toResponse(saved);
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
        Application saved = applicationRepository.save(application);
        publishEvent(saved, "application.withdrawn", "Application withdrawn by candidate");
        return toResponse(saved);
    }

    private Application getApplication(UUID applicationId) {
        return applicationRepository.findById(applicationId)
                .orElseThrow(() ->
                        new ApplicationNotFoundException("Application not found with id: " + applicationId));
    }

    private void publishEvent(Application application, String routingKey, String message) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.NOTIFICATION_EXCHANGE,
                    routingKey,
                    new ApplicationNotificationEvent(
                            application.getApplicationId(),
                            application.getJobId(),
                            application.getCandidateId(),
                            application.getRecruiterId(),
                            application.getStatus(),
                            LocalDateTime.now(),
                            message
                    )
            );
        } catch (Exception ex) {
            log.warn(
                    "Failed to publish application event {} for application {}: {}",
                    routingKey,
                    application.getApplicationId(),
                    ex.getMessage()
            );
        }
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

    /**
     * Resolve resume URL: prefer explicit value from request, fall back to candidate profile.
     * Rejects the application if no resume URL can be determined.
     */
    private String resolveResumeUrl(String requestResumeUrl, UUID candidateId) {
        // If candidate explicitly provided a resume URL, use it
        if (requestResumeUrl != null && !requestResumeUrl.isBlank()) {
            return requestResumeUrl.trim();
        }

        // Try to fetch resume URL from candidate's profile
        String profileResumeUrl = profileServiceClient.getCandidateResumeUrl(candidateId);
        if (profileResumeUrl != null && !profileResumeUrl.isBlank()) {
            log.info("Auto-filled resume URL from candidate profile for candidateId={}", candidateId);
            return profileResumeUrl.trim();
        }

        throw new IllegalArgumentException(
                "Resume is required to apply. Please upload a resume in your profile first."
        );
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
