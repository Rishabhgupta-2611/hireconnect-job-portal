package com.hireconnect.job.service;

import com.hireconnect.job.client.SubscriptionServiceClient;
import com.hireconnect.job.dto.JobRequest;
import com.hireconnect.job.dto.JobResponse;
import com.hireconnect.job.dto.SubscriptionLimitResponse;
import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.enums.JobType;
import com.hireconnect.job.exception.DownstreamServiceException;
import com.hireconnect.job.exception.SubscriptionLimitExceededException;
import com.hireconnect.job.messaging.JobNotificationProducer;
import com.hireconnect.job.repository.JobRepository;
import com.hireconnect.job.util.JobMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests verifying subscription limit enforcement during job creation.
 */
@ExtendWith(MockitoExtension.class)
class JobServiceSubscriptionLimitTest {

    @Mock
    private JobRepository repository;

    @Mock
    private JobNotificationProducer notificationProducer;

    @Mock
    private JobMapper jobMapper;

    @Mock
    private JobSearchIndexer jobSearchIndexer;

    @Mock
    private SubscriptionServiceClient subscriptionServiceClient;

    @InjectMocks
    private JobServiceImpl jobService;

    private static final UUID RECRUITER_ID = UUID.randomUUID();

    // ── Test: FREE plan can create within limit ──────────────────

    @Test
    @DisplayName("FREE plan recruiter can create job when under limit (canPostJob=true)")
    void freePlanCanCreateWithinLimit() {
        // Arrange
        SubscriptionLimitResponse limits = SubscriptionLimitResponse.builder()
                .plan("FREE")
                .status("ACTIVE")
                .jobPostingLimit(3)
                .unlimitedJobPosting(false)
                .canPostJob(true)
                .build();

        when(subscriptionServiceClient.getSubscriptionLimits(RECRUITER_ID)).thenReturn(limits);

        JobRequest request = validJobRequest();
        Job jobEntity = dummyJob(RECRUITER_ID);
        JobResponse expectedResponse = dummyJobResponse();

        when(jobMapper.toEntity(request, RECRUITER_ID)).thenReturn(jobEntity);
        when(repository.save(jobEntity)).thenReturn(jobEntity);
        when(jobMapper.toResponse(jobEntity)).thenReturn(expectedResponse);

        // Act
        JobResponse response = jobService.createJob(RECRUITER_ID, request);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getTitle()).isEqualTo("Test Job");
        verify(repository).save(any(Job.class));
        verify(notificationProducer).sendJobCreated(any());
    }

    // ── Test: Limit reached blocks job creation ─────────────────

    @Test
    @DisplayName("FREE plan recruiter blocked when limit reached (canPostJob=false)")
    void freePlanBlockedWhenLimitReached() {
        // Arrange
        SubscriptionLimitResponse limits = SubscriptionLimitResponse.builder()
                .plan("FREE")
                .status("ACTIVE")
                .jobPostingLimit(3)
                .unlimitedJobPosting(false)
                .canPostJob(false)
                .build();

        when(subscriptionServiceClient.getSubscriptionLimits(RECRUITER_ID)).thenReturn(limits);

        JobRequest request = validJobRequest();

        // Act & Assert
        assertThatThrownBy(() -> jobService.createJob(RECRUITER_ID, request))
                .isInstanceOf(SubscriptionLimitExceededException.class)
                .hasMessage("Your subscription plan limit has been reached. Please upgrade your plan.");

        verify(repository, never()).save(any(Job.class));
        verify(notificationProducer, never()).sendJobCreated(any());
    }

    @Test
    @DisplayName("PROFESSIONAL plan recruiter blocked when limit reached (canPostJob=false)")
    void professionalPlanBlockedWhenLimitReached() {
        // Arrange
        SubscriptionLimitResponse limits = SubscriptionLimitResponse.builder()
                .plan("PROFESSIONAL")
                .status("ACTIVE")
                .jobPostingLimit(20)
                .unlimitedJobPosting(false)
                .canPostJob(false)
                .build();

        when(subscriptionServiceClient.getSubscriptionLimits(RECRUITER_ID)).thenReturn(limits);

        JobRequest request = validJobRequest();

        // Act & Assert
        assertThatThrownBy(() -> jobService.createJob(RECRUITER_ID, request))
                .isInstanceOf(SubscriptionLimitExceededException.class)
                .hasMessage("Your subscription plan limit has been reached. Please upgrade your plan.");

        verify(repository, never()).save(any(Job.class));
    }

    // ── Test: ENTERPRISE unlimited allowed ──────────────────────

    @Test
    @DisplayName("ENTERPRISE plan recruiter can always create jobs (unlimitedJobPosting=true)")
    void enterprisePlanUnlimitedAllowed() {
        // Arrange
        SubscriptionLimitResponse limits = SubscriptionLimitResponse.builder()
                .plan("ENTERPRISE")
                .status("ACTIVE")
                .jobPostingLimit(null)
                .unlimitedJobPosting(true)
                .canPostJob(true)
                .build();

        when(subscriptionServiceClient.getSubscriptionLimits(RECRUITER_ID)).thenReturn(limits);

        JobRequest request = validJobRequest();
        Job jobEntity = dummyJob(RECRUITER_ID);
        JobResponse expectedResponse = dummyJobResponse();

        when(jobMapper.toEntity(request, RECRUITER_ID)).thenReturn(jobEntity);
        when(repository.save(jobEntity)).thenReturn(jobEntity);
        when(jobMapper.toResponse(jobEntity)).thenReturn(expectedResponse);

        // Act
        JobResponse response = jobService.createJob(RECRUITER_ID, request);

        // Assert
        assertThat(response).isNotNull();
        verify(repository).save(any(Job.class));
    }

    @Test
    @DisplayName("ENTERPRISE plan with canPostJob=false but unlimitedJobPosting=true still allows posting")
    void enterprisePlanUnlimitedBypassesCanPostJobFlag() {
        // Even if canPostJob were false, unlimited should override
        SubscriptionLimitResponse limits = SubscriptionLimitResponse.builder()
                .plan("ENTERPRISE")
                .status("ACTIVE")
                .jobPostingLimit(null)
                .unlimitedJobPosting(true)
                .canPostJob(false) // should be ignored because unlimited=true
                .build();

        when(subscriptionServiceClient.getSubscriptionLimits(RECRUITER_ID)).thenReturn(limits);

        JobRequest request = validJobRequest();
        Job jobEntity = dummyJob(RECRUITER_ID);
        JobResponse expectedResponse = dummyJobResponse();

        when(jobMapper.toEntity(request, RECRUITER_ID)).thenReturn(jobEntity);
        when(repository.save(jobEntity)).thenReturn(jobEntity);
        when(jobMapper.toResponse(jobEntity)).thenReturn(expectedResponse);

        // Act
        JobResponse response = jobService.createJob(RECRUITER_ID, request);

        // Assert
        assertThat(response).isNotNull();
        verify(repository).save(any(Job.class));
    }

    // ── Test: Subscription service unavailable gives safe error ─

    @Test
    @DisplayName("Subscription service unavailable throws DownstreamServiceException")
    void subscriptionServiceUnavailableGivesSafeError() {
        // Arrange
        when(subscriptionServiceClient.getSubscriptionLimits(RECRUITER_ID))
                .thenThrow(new DownstreamServiceException(
                        "Subscription service is currently unavailable. Please try again later."));

        JobRequest request = validJobRequest();

        // Act & Assert
        assertThatThrownBy(() -> jobService.createJob(RECRUITER_ID, request))
                .isInstanceOf(DownstreamServiceException.class)
                .hasMessageContaining("Subscription service is currently unavailable");

        verify(repository, never()).save(any(Job.class));
        verify(notificationProducer, never()).sendJobCreated(any());
    }

    @Test
    @DisplayName("Subscription service request failure throws DownstreamServiceException")
    void subscriptionServiceRequestFailureGivesSafeError() {
        // Arrange
        when(subscriptionServiceClient.getSubscriptionLimits(RECRUITER_ID))
                .thenThrow(new DownstreamServiceException(
                        "Subscription service request failed. Please try again later."));

        JobRequest request = validJobRequest();

        // Act & Assert
        assertThatThrownBy(() -> jobService.createJob(RECRUITER_ID, request))
                .isInstanceOf(DownstreamServiceException.class)
                .hasMessageContaining("Subscription service request failed");

        verify(repository, never()).save(any(Job.class));
    }

    // ── Helpers ──────────────────────────────────────────────────

    private JobRequest validJobRequest() {
        JobRequest request = new JobRequest();
        request.setTitle("Test Job");
        request.setCategory("TECHNOLOGY");
        request.setType(JobType.FULL_TIME);
        request.setLocation("Bangalore");
        request.setSalaryMin(1200000.0);
        request.setSalaryMax(2400000.0);
        request.setSkills(List.of("Java", "Spring Boot"));
        request.setExperienceRequired(4);
        request.setDescription("Test job description");
        return request;
    }

    private Job dummyJob(UUID recruiterId) {
        return Job.builder()
                .jobId(1L)
                .title("Test Job")
                .category("TECHNOLOGY")
                .type(JobType.FULL_TIME)
                .location("Bangalore")
                .minSalary(1200000.0)
                .maxSalary(2400000.0)
                .description("Test job description")
                .skills(List.of("Java", "Spring Boot"))
                .experienceRequired(4)
                .postedBy(recruiterId)
                .status(JobStatus.OPEN)
                .postedAt(LocalDateTime.now())
                .viewCount(0L)
                .build();
    }

    private JobResponse dummyJobResponse() {
        return JobResponse.builder()
                .jobId(1L)
                .title("Test Job")
                .status(JobStatus.OPEN)
                .build();
    }
}
