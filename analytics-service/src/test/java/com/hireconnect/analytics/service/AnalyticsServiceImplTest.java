package com.hireconnect.analytics.service;

import com.hireconnect.analytics.client.ApplicationServiceClient;
import com.hireconnect.analytics.client.JobServiceClient;
import com.hireconnect.analytics.client.dto.ApplicationClientResponse;
import com.hireconnect.analytics.client.dto.JobClientResponse;
import com.hireconnect.analytics.config.AuthenticatedUser;
import com.hireconnect.analytics.dto.AnalyticsFilterRequest;
import com.hireconnect.analytics.model.ApplicationStatusValue;
import com.hireconnect.analytics.model.JobStatusValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceImplTest {

    private static final UUID RECRUITER_ID = UUID.randomUUID();

    @Mock
    private JobServiceClient jobServiceClient;

    @Mock
    private ApplicationServiceClient applicationServiceClient;

    @InjectMocks
    private AnalyticsServiceImpl analyticsService;

    @Test
    void getRecruiterSummaryAggregatesJobsApplicationsAndCategories() {
        AnalyticsFilterRequest filter = filter(null, null);

        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(1L, "Java Developer", "Engineering", JobStatusValue.OPEN, 120L, RECRUITER_ID),
                job(2L, "Product Designer", "Design", JobStatusValue.CLOSED, 30L, RECRUITER_ID)
        ));
        when(applicationServiceClient.getApplicationsByJob(1L)).thenReturn(List.of(
                application(1L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 1, 10, 0), LocalDateTime.of(2026, 4, 1, 10, 0)),
                application(1L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 2, 10, 0), LocalDateTime.of(2026, 4, 7, 10, 0))
        ));
        when(applicationServiceClient.getApplicationsByJob(2L)).thenReturn(List.of(
                application(2L, ApplicationStatusValue.REJECTED, LocalDateTime.of(2026, 4, 3, 10, 0), LocalDateTime.of(2026, 4, 5, 10, 0))
        ));

        var summary = analyticsService.getRecruiterSummary(recruiter(), RECRUITER_ID, filter);

        assertThat(summary.getTotalJobs()).isEqualTo(2);
        assertThat(summary.getOpenJobs()).isEqualTo(1);
        assertThat(summary.getClosedJobs()).isEqualTo(1);
        assertThat(summary.getTotalApplications()).isEqualTo(3);
        assertThat(summary.getOfferedCount()).isEqualTo(1);
        assertThat(summary.getRejectedCount()).isEqualTo(1);
        assertThat(summary.getAvgTimeToHireDays()).isEqualTo(5.0);
        assertThat(summary.getViewToApplyRatio()).isEqualTo(0.02);
        assertThat(summary.getTopJobCategories())
                .containsEntry("Design", 1L)
                .containsEntry("Engineering", 1L);
    }

    @Test
    void getJobAnalyticsRejectsRecruitersWhoDoNotOwnTheJob() {
        when(jobServiceClient.getJobById(5L)).thenReturn(
                job(5L, "Other Job", "Engineering", JobStatusValue.OPEN, 10L, UUID.randomUUID())
        );

        assertThatThrownBy(() -> analyticsService.getJobAnalytics(recruiter(), 5L, filter(null, null)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You can access analytics only for your own jobs");
    }

    @Test
    void getPlatformSummaryRequiresAdminRole() {
        assertThatThrownBy(() -> analyticsService.getPlatformSummary(recruiter()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Admin role is required for this analytics view");
    }

    @Test
    void getRecruiterJobAnalyticsListAppliesDateFilterToEachJob() {
        AnalyticsFilterRequest filter = filter(LocalDate.of(2026, 4, 10), LocalDate.of(2026, 4, 15));
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(10L, "Backend Engineer", "Engineering", JobStatusValue.OPEN, 200L, RECRUITER_ID)
        ));
        when(applicationServiceClient.getApplicationsByJob(10L)).thenReturn(List.of(
                application(10L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 5, 10, 0), LocalDateTime.of(2026, 4, 5, 10, 0)),
                application(10L, ApplicationStatusValue.INTERVIEW_SCHEDULED, LocalDateTime.of(2026, 4, 12, 10, 0), LocalDateTime.of(2026, 4, 13, 10, 0))
        ));

        var responses = analyticsService.getRecruiterJobAnalyticsList(recruiter(), RECRUITER_ID, filter);

        assertThat(responses).singleElement().satisfies(response -> {
            assertThat(response.getTotalApplications()).isEqualTo(1);
            assertThat(response.getInterviewScheduledCount()).isEqualTo(1);
            assertThat(response.getViewToApplyRatio()).isEqualTo(0.01);
        });
    }

    private AuthenticatedUser recruiter() {
        return new AuthenticatedUser(RECRUITER_ID, "recruiter@hireconnect.test", "RECRUITER");
    }

    private AnalyticsFilterRequest filter(LocalDate from, LocalDate to) {
        AnalyticsFilterRequest request = new AnalyticsFilterRequest();
        request.setFrom(from);
        request.setTo(to);
        return request;
    }

    private JobClientResponse job(
            Long jobId,
            String title,
            String category,
            JobStatusValue status,
            Long viewCount,
            UUID postedBy
    ) {
        return JobClientResponse.builder()
                .jobId(jobId)
                .title(title)
                .category(category)
                .status(status)
                .viewCount(viewCount)
                .postedBy(postedBy)
                .postedAt(LocalDateTime.of(2026, 4, 1, 8, 0))
                .build();
    }

    private ApplicationClientResponse application(
            Long jobId,
            ApplicationStatusValue status,
            LocalDateTime appliedAt,
            LocalDateTime updatedAt
    ) {
        return ApplicationClientResponse.builder()
                .applicationId(UUID.randomUUID())
                .jobId(jobId)
                .candidateId(UUID.randomUUID())
                .recruiterId(RECRUITER_ID)
                .status(status)
                .appliedAt(appliedAt)
                .updatedAt(updatedAt)
                .build();
    }
}
