package com.hireconnect.interview.service;

import com.hireconnect.interview.client.ApplicationServiceClient;
import com.hireconnect.interview.config.AuthenticatedUser;
import com.hireconnect.interview.config.RabbitMQConfig;
import com.hireconnect.interview.dto.ApplicationStatusUpdateRequest;
import com.hireconnect.interview.dto.ApplicationSummary;
import com.hireconnect.interview.dto.FeedbackUpdateRequest;
import com.hireconnect.interview.dto.InterviewRequest;
import com.hireconnect.interview.dto.InterviewResponse;
import com.hireconnect.interview.dto.RescheduleRequest;
import com.hireconnect.interview.entity.Interview;
import com.hireconnect.interview.enums.ApplicationStatus;
import com.hireconnect.interview.enums.InterviewMode;
import com.hireconnect.interview.enums.InterviewStatus;
import com.hireconnect.interview.event.InterviewNotificationEvent;
import com.hireconnect.interview.exception.InterviewAlreadyExistsException;
import com.hireconnect.interview.exception.InterviewNotFoundException;
import com.hireconnect.interview.repository.InterviewRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InterviewServiceImpl implements InterviewService {

    private static final Set<InterviewStatus> TERMINAL_STATUSES =
            EnumSet.of(InterviewStatus.CANCELLED, InterviewStatus.COMPLETED);

    private final InterviewRepository interviewRepository;
    private final ApplicationServiceClient applicationServiceClient;
    private final RabbitTemplate rabbitTemplate;

    // ─── Schedule ──────────────────────────────────────────────────────

    @Override
    @Transactional
    public InterviewResponse scheduleInterview(AuthenticatedUser currentUser, InterviewRequest request) {
        ensureRecruiter(currentUser);
        ApplicationSummary application = getApplicationSummary(request.getApplicationId());
        assertOwnRecruiter(currentUser, application.getRecruiterId());
        assertApplicationEligibleForInterview(application);
        validateModeDetails(request.getMode(), request.getMeetingLink(), request.getLocation());

        if (interviewRepository.existsByApplicationIdAndStatusNotIn(request.getApplicationId(), TERMINAL_STATUSES)) {
            throw new InterviewAlreadyExistsException("An active interview already exists for this application");
        }

        ensureRecruiterSlotAvailable(application.getRecruiterId(), request.getScheduledAt(), null);

        Interview interview = Interview.builder()
                .applicationId(application.getApplicationId())
                .candidateId(application.getCandidateId())
                .recruiterId(application.getRecruiterId())
                .scheduledAt(request.getScheduledAt())
                .mode(request.getMode())
                .meetingLink(normalizeMeetingLink(request.getMode(), request.getMeetingLink()))
                .location(normalizeLocation(request.getMode(), request.getLocation()))
                .status(InterviewStatus.SCHEDULED)
                .notes(normalizeOptional(request.getNotes()))
                .build();

        Interview saved = interviewRepository.save(interview);
        applicationServiceClient.updateStatus(
                saved.getApplicationId(),
                new ApplicationStatusUpdateRequest(ApplicationStatus.INTERVIEW_SCHEDULED)
        );
        publishEvent(saved, "interview.scheduled", "INTERVIEW_SCHEDULED",
                "Interview scheduled for " + saved.getScheduledAt());
        return toResponse(saved);
    }

    // ─── Confirm ───────────────────────────────────────────────────────

    @Override
    @Transactional
    public InterviewResponse confirmInterview(UUID interviewId, AuthenticatedUser currentUser) {
        ensureCandidate(currentUser);
        Interview interview = getInterview(interviewId);
        assertOwnCandidate(currentUser, interview.getCandidateId());

        if (interview.getStatus() == InterviewStatus.CONFIRMED) {
            return toResponse(interview);
        }
        assertValidTransition(interview.getStatus(), InterviewStatus.CONFIRMED);

        interview.setStatus(InterviewStatus.CONFIRMED);
        Interview saved = interviewRepository.save(interview);
        publishEvent(saved, "interview.confirmed", "INTERVIEW_CONFIRMED", "Interview confirmed");
        return toResponse(saved);
    }

    // ─── Reschedule ────────────────────────────────────────────────────

    @Override
    @Transactional
    public InterviewResponse rescheduleInterview(
            UUID interviewId,
            RescheduleRequest request,
            AuthenticatedUser currentUser
    ) {
        Interview interview = getInterview(interviewId);
        assertCanReschedule(currentUser, interview);

        if (request.getNewScheduledAt().equals(interview.getScheduledAt())) {
            return toResponse(interview);
        }

        if (interview.getStatus().isTerminal()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Terminal interviews cannot be rescheduled");
        }

        ensureRecruiterSlotAvailable(interview.getRecruiterId(), request.getNewScheduledAt(), interview.getInterviewId());
        interview.setScheduledAt(request.getNewScheduledAt());
        interview.setStatus(InterviewStatus.RESCHEDULED);

        Interview saved = interviewRepository.save(interview);
        publishEvent(saved, "interview.rescheduled", "INTERVIEW_RESCHEDULED",
                "Interview rescheduled to " + saved.getScheduledAt());
        return toResponse(saved);
    }

    // ─── Cancel ────────────────────────────────────────────────────────

    @Override
    @Transactional
    public InterviewResponse cancelInterview(UUID interviewId, AuthenticatedUser currentUser) {
        Interview interview = getInterview(interviewId);

        if (isCandidate(currentUser)) {
            assertOwnCandidate(currentUser, interview.getCandidateId());
        } else if (isRecruiter(currentUser)) {
            assertOwnRecruiter(currentUser, interview.getRecruiterId());
        } else {
            throw new AccessDeniedException("Only the assigned candidate or recruiter can cancel this interview");
        }

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            return toResponse(interview);
        }

        assertValidTransition(interview.getStatus(), InterviewStatus.CANCELLED);
        interview.setStatus(InterviewStatus.CANCELLED);

        Interview saved = interviewRepository.save(interview);
        publishEvent(saved, "interview.cancelled", "INTERVIEW_CANCELLED", "Interview cancelled");
        return toResponse(saved);
    }

    // ─── Complete ──────────────────────────────────────────────────────

    @Override
    @Transactional
    public InterviewResponse completeInterview(UUID interviewId, AuthenticatedUser currentUser) {
        ensureRecruiter(currentUser);
        Interview interview = getInterview(interviewId);
        assertOwnRecruiter(currentUser, interview.getRecruiterId());

        if (interview.getStatus() == InterviewStatus.COMPLETED) {
            return toResponse(interview);
        }

        assertValidTransition(interview.getStatus(), InterviewStatus.COMPLETED);
        interview.setStatus(InterviewStatus.COMPLETED);

        Interview saved = interviewRepository.save(interview);
        publishEvent(saved, "interview.completed", "INTERVIEW_COMPLETED", "Interview completed");
        return toResponse(saved);
    }

    // ─── Feedback ──────────────────────────────────────────────────────

    @Override
    @Transactional
    public InterviewResponse updateFeedback(
            UUID interviewId,
            FeedbackUpdateRequest request,
            AuthenticatedUser currentUser
    ) {
        ensureRecruiter(currentUser);
        Interview interview = getInterview(interviewId);
        assertOwnRecruiter(currentUser, interview.getRecruiterId());

        if (interview.getStatus() != InterviewStatus.COMPLETED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Feedback can be added only after the interview is marked COMPLETED"
            );
        }

        interview.setFeedback(normalizeRequired(request.getFeedback(), "Feedback is required"));
        Interview saved = interviewRepository.save(interview);
        publishEvent(saved, "interview.feedback.updated", "INTERVIEW_FEEDBACK_UPDATED",
                "Interview feedback updated");
        return toResponse(saved);
    }

    // ─── Read operations ───────────────────────────────────────────────

    @Override
    public InterviewResponse getInterviewById(UUID interviewId, AuthenticatedUser currentUser) {
        Interview interview = getInterview(interviewId);
        assertCanAccess(currentUser, interview);
        return toResponse(interview);
    }

    @Override
    public List<InterviewResponse> getByApplicationId(UUID applicationId, AuthenticatedUser currentUser) {
        // Recruiters and admins can view interviews for an application
        if (!isRecruiter(currentUser) && !isAdmin(currentUser)) {
            throw new AccessDeniedException("Only recruiters or admins can view interviews by application");
        }
        return interviewRepository.findByApplicationId(applicationId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<InterviewResponse> getOwnCandidateInterviews(AuthenticatedUser currentUser) {
        ensureCandidate(currentUser);
        return interviewRepository.findAllByCandidateIdOrderByScheduledAtAsc(currentUser.userId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<InterviewResponse> getCandidateInterviews(UUID candidateId, AuthenticatedUser currentUser) {
        if (!isAdmin(currentUser)) {
            ensureCandidate(currentUser);
            assertOwnCandidate(currentUser, candidateId);
        }
        return interviewRepository.findAllByCandidateIdOrderByScheduledAtAsc(candidateId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<InterviewResponse> getOwnRecruiterInterviews(AuthenticatedUser currentUser) {
        ensureRecruiter(currentUser);
        return interviewRepository.findAllByRecruiterIdOrderByScheduledAtAsc(currentUser.userId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<InterviewResponse> getRecruiterInterviews(UUID recruiterId, AuthenticatedUser currentUser) {
        if (!isAdmin(currentUser)) {
            ensureRecruiter(currentUser);
            assertOwnRecruiter(currentUser, recruiterId);
        }
        return interviewRepository.findAllByRecruiterIdOrderByScheduledAtAsc(recruiterId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<InterviewResponse> getByStatus(InterviewStatus status) {
        return interviewRepository.findByStatus(status)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<InterviewResponse> getByDateRange(LocalDateTime start, LocalDateTime end) {
        return interviewRepository.findByScheduledAtBetween(start, end)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<InterviewResponse> getAllInterviewsForAdmin() {
        return interviewRepository.findAllByOrderByScheduledAtAsc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // ─── Private helpers ───────────────────────────────────────────────

    private Interview getInterview(UUID interviewId) {
        return interviewRepository.findById(interviewId)
                .orElseThrow(() ->
                        new InterviewNotFoundException("Interview not found with id: " + interviewId));
    }

    private ApplicationSummary getApplicationSummary(UUID applicationId) {
        try {
            return applicationServiceClient.getApplicationById(applicationId);
        } catch (FeignException.NotFound ex) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Application not found with id: " + applicationId
            );
        } catch (FeignException.Forbidden ex) {
            throw new AccessDeniedException("You are not allowed to access this application");
        } catch (FeignException ex) {
            log.warn("Application-service error for application {}: {}", applicationId, ex.getMessage());
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Application service is unavailable"
            );
        }
    }

    private void assertApplicationEligibleForInterview(ApplicationSummary application) {
        if (application.getStatus() != ApplicationStatus.SHORTLISTED
                && application.getStatus() != ApplicationStatus.INTERVIEW_SCHEDULED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interview can be scheduled only for shortlisted applications"
            );
        }
    }

    private void ensureRecruiterSlotAvailable(UUID recruiterId, LocalDateTime scheduledAt, UUID currentInterviewId) {
        boolean slotTaken = currentInterviewId == null
                ? interviewRepository.existsByRecruiterIdAndScheduledAtAndStatusNotIn(
                        recruiterId,
                        scheduledAt,
                        TERMINAL_STATUSES
                )
                : interviewRepository.existsByRecruiterIdAndScheduledAtAndInterviewIdNotAndStatusNotIn(
                        recruiterId,
                        scheduledAt,
                        currentInterviewId,
                        TERMINAL_STATUSES
                );

        if (slotTaken) {
            throw new InterviewAlreadyExistsException(
                    "Recruiter already has another active interview scheduled at this time"
            );
        }
    }

    private void assertValidTransition(InterviewStatus currentStatus, InterviewStatus newStatus) {
        if (!currentStatus.canTransitionTo(newStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invalid status transition from " + currentStatus + " to " + newStatus
            );
        }
    }

    private void validateModeDetails(InterviewMode mode, String meetingLink, String location) {
        if (mode.requiresMeetingLink() && !StringUtils.hasText(meetingLink)) {
            throw new IllegalArgumentException("Meeting link is required for ONLINE interviews");
        }
        if (mode.requiresLocation() && !StringUtils.hasText(location)) {
            throw new IllegalArgumentException("Location is required for IN_PERSON interviews");
        }
    }

    private void publishEvent(Interview interview, String routingKey, String eventType, String message) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.NOTIFICATION_EXCHANGE,
                    routingKey,
                    new InterviewNotificationEvent(
                            interview.getInterviewId(),
                            interview.getApplicationId(),
                            interview.getCandidateId(),
                            interview.getRecruiterId(),
                            interview.getScheduledAt(),
                            interview.getStatus(),
                            message,
                            eventType,
                            LocalDateTime.now()
                    )
            );
        } catch (Exception ex) {
            log.warn(
                    "Failed to publish interview event {} for interview {}: {}",
                    routingKey,
                    interview.getInterviewId(),
                    ex.getMessage()
            );
        }
    }

    private void assertCanAccess(AuthenticatedUser currentUser, Interview interview) {
        if (isAdmin(currentUser)) {
            return;
        }
        if (isCandidate(currentUser) && currentUser.userId().equals(interview.getCandidateId())) {
            return;
        }
        if (isRecruiter(currentUser) && currentUser.userId().equals(interview.getRecruiterId())) {
            return;
        }
        throw new AccessDeniedException("You are not allowed to access this interview");
    }

    private void assertCanReschedule(AuthenticatedUser currentUser, Interview interview) {
        if (isCandidate(currentUser)) {
            assertOwnCandidate(currentUser, interview.getCandidateId());
            return;
        }
        if (isRecruiter(currentUser)) {
            assertOwnRecruiter(currentUser, interview.getRecruiterId());
            return;
        }
        throw new AccessDeniedException("Only the candidate or recruiter assigned to the interview can reschedule it");
    }

    private void assertOwnCandidate(AuthenticatedUser currentUser, UUID candidateId) {
        if (!currentUser.userId().equals(candidateId)) {
            throw new AccessDeniedException("You can access only your own interview data");
        }
    }

    private void assertOwnRecruiter(AuthenticatedUser currentUser, UUID recruiterId) {
        if (!currentUser.userId().equals(recruiterId)) {
            throw new AccessDeniedException("You can manage only interviews for your own jobs");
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

    private String normalizeMeetingLink(InterviewMode mode, String meetingLink) {
        String normalized = normalizeOptional(meetingLink);
        return mode.requiresMeetingLink() ? normalized : null;
    }

    private String normalizeLocation(InterviewMode mode, String location) {
        String normalized = normalizeOptional(location);
        return mode.requiresLocation() ? normalized : null;
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private String normalizeRequired(String value, String message) {
        String normalized = normalizeOptional(value);
        if (normalized == null) {
            throw new IllegalArgumentException(message);
        }
        return normalized;
    }

    private InterviewResponse toResponse(Interview interview) {
        return InterviewResponse.builder()
                .interviewId(interview.getInterviewId())
                .applicationId(interview.getApplicationId())
                .candidateId(interview.getCandidateId())
                .recruiterId(interview.getRecruiterId())
                .scheduledAt(interview.getScheduledAt())
                .mode(interview.getMode())
                .meetingLink(interview.getMeetingLink())
                .location(interview.getLocation())
                .status(interview.getStatus())
                .notes(interview.getNotes())
                .feedback(interview.getFeedback())
                .createdAt(interview.getCreatedAt())
                .updatedAt(interview.getUpdatedAt())
                .build();
    }
}
