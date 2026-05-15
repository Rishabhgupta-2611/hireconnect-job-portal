package com.hireconnect.interview.service;

import com.hireconnect.interview.client.ApplicationServiceClient;
import com.hireconnect.interview.config.AuthenticatedUser;
import com.hireconnect.interview.config.RabbitMQConfig;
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
import com.hireconnect.interview.repository.InterviewRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterviewServiceImplTest {

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private ApplicationServiceClient applicationServiceClient;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private InterviewServiceImpl interviewService;

    @Test
    void scheduleInterviewPersistsUpdatesApplicationAndPublishesEvent() {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        LocalDateTime scheduledAt = LocalDateTime.now().plusDays(2).withNano(0);
        AuthenticatedUser recruiter = new AuthenticatedUser(recruiterId, "recruiter@hireconnect.com", "RECRUITER");
        InterviewRequest request = new InterviewRequest(
                applicationId,
                scheduledAt,
                InterviewMode.ONLINE,
                "https://meet.hireconnect.dev/" + applicationId,
                null,
                "Technical round"
        );

        when(applicationServiceClient.getApplicationById(applicationId))
                .thenReturn(new ApplicationSummary(applicationId, 1001L, candidateId, recruiterId, ApplicationStatus.SHORTLISTED));
        when(interviewRepository.existsByApplicationIdAndStatusNotIn(eq(applicationId), any())).thenReturn(false);
        when(interviewRepository.existsByRecruiterIdAndScheduledAtAndStatusNotIn(eq(recruiterId), eq(scheduledAt), any())).thenReturn(false);
        when(interviewRepository.save(any(Interview.class))).thenAnswer(invocation -> {
            Interview interview = invocation.getArgument(0);
            interview.setInterviewId(UUID.randomUUID());
            interview.setCreatedAt(LocalDateTime.now());
            interview.setUpdatedAt(LocalDateTime.now());
            return interview;
        });

        InterviewResponse response = interviewService.scheduleInterview(recruiter, request);

        assertEquals(applicationId, response.getApplicationId());
        assertEquals(candidateId, response.getCandidateId());
        assertEquals(recruiterId, response.getRecruiterId());
        assertEquals(InterviewStatus.SCHEDULED, response.getStatus());
        assertEquals("https://meet.hireconnect.dev/" + applicationId, response.getMeetingLink());
        assertNotNull(response.getInterviewId());
        verify(applicationServiceClient).updateStatus(eq(applicationId), any());
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.NOTIFICATION_EXCHANGE),
                eq("interview.scheduled"),
                any(InterviewNotificationEvent.class)
        );
    }

    @Test
    void scheduleInterviewRejectsMissingMeetingLinkForOnlineMode() {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        AuthenticatedUser recruiter = new AuthenticatedUser(recruiterId, "recruiter@hireconnect.com", "RECRUITER");
        InterviewRequest request = new InterviewRequest(
                applicationId,
                LocalDateTime.now().plusDays(1),
                InterviewMode.ONLINE,
                " ",
                null,
                null
        );

        when(applicationServiceClient.getApplicationById(applicationId))
                .thenReturn(new ApplicationSummary(applicationId, 1001L, candidateId, recruiterId, ApplicationStatus.SHORTLISTED));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> interviewService.scheduleInterview(recruiter, request)
        );

        assertEquals("Meeting link is required for ONLINE interviews", exception.getMessage());
        verify(interviewRepository, never()).save(any(Interview.class));
    }

    @Test
    void rescheduleWithSameTimeReturnsExistingInterviewWithoutSaving() {
        UUID interviewId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        LocalDateTime scheduledAt = LocalDateTime.now().plusDays(3).withNano(0);
        AuthenticatedUser candidate = new AuthenticatedUser(candidateId, "candidate@hireconnect.com", "CANDIDATE");
        Interview interview = interview(candidateId, UUID.randomUUID(), InterviewStatus.SCHEDULED, scheduledAt);
        interview.setInterviewId(interviewId);

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));

        InterviewResponse response = interviewService.rescheduleInterview(
                interviewId,
                new RescheduleRequest(scheduledAt),
                candidate
        );

        assertEquals(interviewId, response.getInterviewId());
        assertEquals(scheduledAt, response.getScheduledAt());
        verify(interviewRepository, never()).save(any(Interview.class));
    }

    @Test
    void updateFeedbackRequiresCompletedInterview() {
        UUID recruiterId = UUID.randomUUID();
        UUID interviewId = UUID.randomUUID();
        AuthenticatedUser recruiter = new AuthenticatedUser(recruiterId, "recruiter@hireconnect.com", "RECRUITER");
        Interview interview = interview(UUID.randomUUID(), recruiterId, InterviewStatus.CONFIRMED, LocalDateTime.now().plusDays(2));
        interview.setInterviewId(interviewId);

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> interviewService.updateFeedback(interviewId, new FeedbackUpdateRequest("Strong backend skills"), recruiter)
        );

        assertEquals("Feedback can be added only after the interview is marked COMPLETED", exception.getReason());
    }

    @Test
    void confirmInterviewReturnsExistingResponseWhenAlreadyConfirmed() {
        UUID candidateId = UUID.randomUUID();
        UUID interviewId = UUID.randomUUID();
        AuthenticatedUser candidate = new AuthenticatedUser(candidateId, "candidate@hireconnect.com", "CANDIDATE");
        Interview interview = interview(candidateId, UUID.randomUUID(), InterviewStatus.CONFIRMED, LocalDateTime.now().plusDays(1));
        interview.setInterviewId(interviewId);

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));

        InterviewResponse response = interviewService.confirmInterview(interviewId, candidate);

        assertEquals(InterviewStatus.CONFIRMED, response.getStatus());
        verify(interviewRepository, never()).save(any(Interview.class));
    }

    @Test
    void getInterviewByIdRejectsUnauthorizedCandidate() {
        UUID candidateId = UUID.randomUUID();
        UUID otherCandidateId = UUID.randomUUID();
        UUID interviewId = UUID.randomUUID();
        Interview interview = interview(candidateId, UUID.randomUUID(), InterviewStatus.SCHEDULED, LocalDateTime.now().plusDays(1));
        interview.setInterviewId(interviewId);

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));

        assertThrows(
                AccessDeniedException.class,
                () -> interviewService.getInterviewById(
                        interviewId,
                        new AuthenticatedUser(otherCandidateId, "intruder@hireconnect.com", "CANDIDATE")
                )
        );
    }

    @Test
    void scheduleInterviewRejectsConflictingRecruiterSlot() {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        LocalDateTime scheduledAt = LocalDateTime.now().plusDays(2).withNano(0);
        AuthenticatedUser recruiter = new AuthenticatedUser(recruiterId, "recruiter@hireconnect.com", "RECRUITER");
        InterviewRequest request = new InterviewRequest(
                applicationId,
                scheduledAt,
                InterviewMode.PHONE,
                null,
                null,
                null
        );

        when(applicationServiceClient.getApplicationById(applicationId))
                .thenReturn(new ApplicationSummary(applicationId, 1001L, candidateId, recruiterId, ApplicationStatus.SHORTLISTED));
        when(interviewRepository.existsByApplicationIdAndStatusNotIn(eq(applicationId), any())).thenReturn(false);
        when(interviewRepository.existsByRecruiterIdAndScheduledAtAndStatusNotIn(eq(recruiterId), eq(scheduledAt), any())).thenReturn(true);

        InterviewAlreadyExistsException exception = assertThrows(
                InterviewAlreadyExistsException.class,
                () -> interviewService.scheduleInterview(recruiter, request)
        );

        assertEquals("Recruiter already has another active interview scheduled at this time", exception.getMessage());
    }

    private Interview interview(UUID candidateId, UUID recruiterId, InterviewStatus status, LocalDateTime scheduledAt) {
        return Interview.builder()
                .applicationId(UUID.randomUUID())
                .candidateId(candidateId)
                .recruiterId(recruiterId)
                .scheduledAt(scheduledAt)
                .mode(InterviewMode.ONLINE)
                .meetingLink("https://meet.hireconnect.dev/interview")
                .status(status)
                .notes("Technical interview")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }
}
