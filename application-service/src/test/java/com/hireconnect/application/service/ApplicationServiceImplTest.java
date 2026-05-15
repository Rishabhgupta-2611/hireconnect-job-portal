package com.hireconnect.application.service;

import com.hireconnect.application.client.JobServiceClient;
import com.hireconnect.application.config.AuthenticatedUser;
import com.hireconnect.application.config.RabbitMQConfig;
import com.hireconnect.application.dto.ApplicationRequest;
import com.hireconnect.application.entity.Application;
import com.hireconnect.application.enums.ApplicationStatus;
import com.hireconnect.application.event.ApplicationNotificationEvent;
import com.hireconnect.application.exception.DuplicateApplicationException;
import com.hireconnect.application.exception.InvalidApplicationStateException;
import com.hireconnect.application.repository.ApplicationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceImplTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private JobServiceClient jobServiceClient;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private ApplicationServiceImpl applicationService;

    @Test
    void submitApplicationPersistsNormalizedPayloadAndPublishesEvent() {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        ApplicationRequest request = new ApplicationRequest();
        request.setJobId(101L);
        request.setCoverLetter("  Excited to apply  ");
        request.setResumeUrl("https://cdn.hireconnect.dev/resume.pdf");

        when(applicationRepository.existsByJobIdAndCandidateId(101L, candidateId)).thenReturn(false);
        when(jobServiceClient.getRecruiterIdByJobId(101L)).thenReturn(recruiterId);
        when(applicationRepository.save(any(Application.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = applicationService.submitApplication(candidate(candidateId), request);

        ArgumentCaptor<Application> captor = ArgumentCaptor.forClass(Application.class);
        verify(applicationRepository).save(captor.capture());
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.NOTIFICATION_EXCHANGE),
                eq("application.submitted"),
                any(ApplicationNotificationEvent.class)
        );

        assertThat(captor.getValue().getCoverLetter()).isEqualTo("Excited to apply");
        assertThat(response.getCandidateId()).isEqualTo(candidateId);
        assertThat(response.getRecruiterId()).isEqualTo(recruiterId);
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    void submitApplicationRejectsDuplicates() {
        UUID candidateId = UUID.randomUUID();
        ApplicationRequest request = new ApplicationRequest();
        request.setJobId(202L);
        request.setResumeUrl("https://cdn.hireconnect.dev/resume.pdf");

        when(applicationRepository.existsByJobIdAndCandidateId(202L, candidateId)).thenReturn(true);

        assertThatThrownBy(() -> applicationService.submitApplication(candidate(candidateId), request))
                .isInstanceOf(DuplicateApplicationException.class)
                .hasMessage("Candidate has already applied to this job");

        verify(applicationRepository, never()).save(any(Application.class));
    }

    @Test
    void updateStatusSavesValidRecruiterTransition() {
        UUID recruiterId = UUID.randomUUID();
        Application application = application(UUID.randomUUID(), recruiterId, ApplicationStatus.APPLIED);

        when(applicationRepository.findById(application.getApplicationId())).thenReturn(Optional.of(application));
        when(applicationRepository.save(any(Application.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = applicationService.updateStatus(
                application.getApplicationId(),
                ApplicationStatus.SHORTLISTED,
                recruiter(recruiterId)
        );

        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.NOTIFICATION_EXCHANGE),
                eq("application.status.updated"),
                any(ApplicationNotificationEvent.class)
        );
    }

    @Test
    void updateStatusRejectsInvalidPipelineTarget() {
        UUID recruiterId = UUID.randomUUID();
        Application application = application(UUID.randomUUID(), recruiterId, ApplicationStatus.APPLIED);
        when(applicationRepository.findById(application.getApplicationId())).thenReturn(Optional.of(application));

        assertThatThrownBy(() -> applicationService.updateStatus(
                application.getApplicationId(),
                ApplicationStatus.OFFERED,
                recruiter(recruiterId)
        )).isInstanceOf(InvalidApplicationStateException.class)
                .hasMessageContaining("Invalid status transition");
    }

    @Test
    void withdrawApplicationRejectsTerminalStates() {
        UUID candidateId = UUID.randomUUID();
        Application application = application(UUID.randomUUID(), UUID.randomUUID(), ApplicationStatus.REJECTED);
        application.setCandidateId(candidateId);
        when(applicationRepository.findById(application.getApplicationId())).thenReturn(Optional.of(application));

        assertThatThrownBy(() -> applicationService.withdrawApplication(application.getApplicationId(), candidate(candidateId)))
                .isInstanceOf(InvalidApplicationStateException.class)
                .hasMessage("Application cannot be withdrawn after it reaches a final decision");
    }

    @Test
    void getOwnRecruiterApplicationsByStatusDelegatesToRepository() {
        UUID recruiterId = UUID.randomUUID();
        Application application = application(UUID.randomUUID(), recruiterId, ApplicationStatus.SHORTLISTED);
        when(applicationRepository.findAllByRecruiterIdAndStatusOrderByAppliedAtDesc(recruiterId, ApplicationStatus.SHORTLISTED))
                .thenReturn(List.of(application));

        var responses = applicationService.getOwnRecruiterApplicationsByStatus(
                ApplicationStatus.SHORTLISTED,
                recruiter(recruiterId)
        );

        assertThat(responses).singleElement().extracting("status").isEqualTo(ApplicationStatus.SHORTLISTED);
    }

    private AuthenticatedUser candidate(UUID candidateId) {
        return new AuthenticatedUser(candidateId, "candidate@hireconnect.test", "CANDIDATE");
    }

    private AuthenticatedUser recruiter(UUID recruiterId) {
        return new AuthenticatedUser(recruiterId, "recruiter@hireconnect.test", "RECRUITER");
    }

    private Application application(UUID id, UUID recruiterId, ApplicationStatus status) {
        return Application.builder()
                .applicationId(id)
                .jobId(101L)
                .candidateId(UUID.randomUUID())
                .recruiterId(recruiterId)
                .appliedAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .status(status)
                .coverLetter("Cover letter")
                .resumeUrl("https://cdn.hireconnect.dev/resume.pdf")
                .build();
    }
}
