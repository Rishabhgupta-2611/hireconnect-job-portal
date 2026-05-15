package com.hireconnect.analytics;

import com.hireconnect.analytics.client.ApplicationServiceClient;
import com.hireconnect.analytics.client.JobServiceClient;
import com.hireconnect.analytics.client.dto.ApplicationClientResponse;
import com.hireconnect.analytics.client.dto.JobClientResponse;
import com.hireconnect.analytics.config.AuthenticatedUser;
import com.hireconnect.analytics.model.ApplicationStatusValue;
import com.hireconnect.analytics.model.JobStatusValue;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "jwt.secret=6uL8vN4qR2xT9mK5pC7wD1fH3sA0yB8eJ4rZ6tV2nM9qP5kL7cX1dF3hG8sW0y",
        "eureka.client.enabled=false"
})
@AutoConfigureMockMvc
class AnalyticsResourceIntegrationTests {

    private static final UUID RECRUITER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID OTHER_RECRUITER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID ADMIN_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JobServiceClient jobServiceClient;

    @MockitoBean
    private ApplicationServiceClient applicationServiceClient;

    @BeforeEach
    void setUp() {
        reset(jobServiceClient, applicationServiceClient);
    }

    // ── Recruiter own analytics success ──

    @Test
    void returnsRecruiterMeSummary() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(101L, "Java Developer", "Engineering", JobStatusValue.OPEN, 120L),
                job(102L, "QA Engineer", "Quality", JobStatusValue.CLOSED, 80L)
        ));
        when(applicationServiceClient.getApplicationsByJob(101L)).thenReturn(List.of(
                application(101L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 3, 10, 0), LocalDateTime.of(2026, 4, 3, 10, 0)),
                application(101L, ApplicationStatusValue.SHORTLISTED, LocalDateTime.of(2026, 4, 4, 10, 0), LocalDateTime.of(2026, 4, 5, 10, 0)),
                application(101L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 5, 10, 0), LocalDateTime.of(2026, 4, 10, 10, 0))
        ));
        when(applicationServiceClient.getApplicationsByJob(102L)).thenReturn(List.of(
                application(102L, ApplicationStatusValue.REJECTED, LocalDateTime.of(2026, 4, 6, 10, 0), LocalDateTime.of(2026, 4, 8, 10, 0))
        ));

        mockMvc.perform(get("/api/v1/analytics/recruiter/me")
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recruiterId").value(RECRUITER_ID.toString()))
                .andExpect(jsonPath("$.totalJobs").value(2))
                .andExpect(jsonPath("$.openJobs").value(1))
                .andExpect(jsonPath("$.closedJobs").value(1))
                .andExpect(jsonPath("$.totalApplications").value(4))
                .andExpect(jsonPath("$.appliedCount").value(1))
                .andExpect(jsonPath("$.shortlistedCount").value(1))
                .andExpect(jsonPath("$.offeredCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1));
    }

    @Test
    void rejectsAnonymousAccessToProtectedAnalyticsEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/recruiter/me"))
                .andExpect(status().isForbidden());
    }

    @Test
    void returnsRecruiterSummaryById() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(101L, "Java Developer", "Engineering", JobStatusValue.OPEN, 120L),
                job(102L, "QA Engineer", "Quality", JobStatusValue.CLOSED, 80L)
        ));
        when(applicationServiceClient.getApplicationsByJob(101L)).thenReturn(List.of(
                application(101L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 3, 10, 0), LocalDateTime.of(2026, 4, 3, 10, 0)),
                application(101L, ApplicationStatusValue.SHORTLISTED, LocalDateTime.of(2026, 4, 4, 10, 0), LocalDateTime.of(2026, 4, 5, 10, 0)),
                application(101L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 5, 10, 0), LocalDateTime.of(2026, 4, 10, 10, 0))
        ));
        when(applicationServiceClient.getApplicationsByJob(102L)).thenReturn(List.of(
                application(102L, ApplicationStatusValue.REJECTED, LocalDateTime.of(2026, 4, 6, 10, 0), LocalDateTime.of(2026, 4, 8, 10, 0))
        ));

        mockMvc.perform(get("/api/v1/analytics/recruiter/{recruiterId}", RECRUITER_ID)
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recruiterId").value(RECRUITER_ID.toString()))
                .andExpect(jsonPath("$.totalJobs").value(2))
                .andExpect(jsonPath("$.openJobs").value(1))
                .andExpect(jsonPath("$.closedJobs").value(1))
                .andExpect(jsonPath("$.totalApplications").value(4))
                .andExpect(jsonPath("$.appliedCount").value(1))
                .andExpect(jsonPath("$.shortlistedCount").value(1))
                .andExpect(jsonPath("$.offeredCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.avgTimeToHireDays").value(5.0))
                .andExpect(jsonPath("$.viewToApplyRatio").value(0.02))
                .andExpect(jsonPath("$.topJobCategories.Engineering").value(1));
    }

    // ── Recruiter cannot access other recruiter analytics ──

    @Test
    void rejectsRecruiterAccessToAnotherRecruiterDashboard() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/recruiter/{recruiterId}", OTHER_RECRUITER_ID)
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isForbidden());
    }

    // ── Recruiter job analytics success ──

    @Test
    void returnsJobDashboardMetrics() throws Exception {
        when(jobServiceClient.getJobById(301L)).thenReturn(
                job(301L, "Product Manager", "Product", JobStatusValue.OPEN, 50L)
        );
        when(applicationServiceClient.getApplicationsByJob(301L)).thenReturn(List.of(
                application(301L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 5, 10, 0), LocalDateTime.of(2026, 4, 5, 10, 0)),
                application(301L, ApplicationStatusValue.SHORTLISTED, LocalDateTime.of(2026, 4, 6, 11, 0), LocalDateTime.of(2026, 4, 7, 11, 0)),
                application(301L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 8, 9, 0), LocalDateTime.of(2026, 4, 12, 9, 0))
        ));

        mockMvc.perform(get("/api/v1/analytics/jobs/{jobId}", 301L)
                        .with(authentication(recruiterAuthentication(RECRUITER_ID)))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value(301))
                .andExpect(jsonPath("$.title").value("Product Manager"))
                .andExpect(jsonPath("$.viewCount").value(50))
                .andExpect(jsonPath("$.totalApplications").value(3))
                .andExpect(jsonPath("$.shortlistedCount").value(1))
                .andExpect(jsonPath("$.offeredCount").value(1))
                .andExpect(jsonPath("$.avgTimeToHireDays").value(4.0))
                .andExpect(jsonPath("$.viewToApplyRatio").value(0.06));
    }

    // ── Recruiter cannot access another recruiter's job analytics ──

    @Test
    void rejectsRecruiterAccessToOtherRecruitersJob() throws Exception {
        JobClientResponse otherJob = JobClientResponse.builder()
                .jobId(501L)
                .title("Other Job")
                .category("Other")
                .postedBy(OTHER_RECRUITER_ID)
                .status(JobStatusValue.OPEN)
                .viewCount(10L)
                .build();
        when(jobServiceClient.getJobById(501L)).thenReturn(otherJob);

        mockMvc.perform(get("/api/v1/analytics/jobs/{jobId}", 501L)
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isForbidden());
    }

    // ── Admin platform analytics success ──

    @Test
    void returnsPlatformSummaryForAdmin() throws Exception {
        when(jobServiceClient.getAllJobs()).thenReturn(List.of(
                job(401L, "Frontend Engineer", "Engineering", JobStatusValue.OPEN, 90L),
                job(402L, "UX Designer", "Design", JobStatusValue.OPEN, 60L),
                job(403L, "Backend Lead", "Engineering", JobStatusValue.CLOSED, 30L),
                job(404L, "DevOps Engineer", "Engineering", JobStatusValue.PAUSED, 20L)
        ));
        when(applicationServiceClient.getAllApplications()).thenReturn(List.of(
                application(401L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 5, 10, 0), LocalDateTime.of(2026, 4, 5, 10, 0)),
                application(401L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 6, 10, 0), LocalDateTime.of(2026, 4, 11, 10, 0)),
                application(402L, ApplicationStatusValue.REJECTED, LocalDateTime.of(2026, 4, 7, 10, 0), LocalDateTime.of(2026, 4, 9, 10, 0))
        ));

        mockMvc.perform(get("/api/v1/analytics/admin")
                        .with(authentication(adminAuthentication())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").value(4))
                .andExpect(jsonPath("$.openJobs").value(2))
                .andExpect(jsonPath("$.closedJobs").value(1))
                .andExpect(jsonPath("$.pausedJobs").value(1))
                .andExpect(jsonPath("$.totalApplications").value(3))
                .andExpect(jsonPath("$.offeredCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.avgTimeToHireDays").value(5.0))
                .andExpect(jsonPath("$.topJobCategories.Engineering").value(3))
                .andExpect(jsonPath("$.topJobCategories.Design").value(1));
    }

    // ── Downstream service unavailable returns 503 ──

    @Test
    void returns503WhenJobServiceDown() throws Exception {
        Request request = Request.create(Request.HttpMethod.GET, "/api/v1/jobs/internal/recruiter/" + RECRUITER_ID,
                Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID))
                .thenThrow(new FeignException.ServiceUnavailable(
                        "Service unavailable", request, null, null));

        mockMvc.perform(get("/api/v1/analytics/recruiter/me")
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void returns503WhenApplicationServiceDown() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(601L, "Test Job", "Test", JobStatusValue.OPEN, 10L)
        ));
        Request request = Request.create(Request.HttpMethod.GET, "/api/v1/applications/job/601",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
        when(applicationServiceClient.getApplicationsByJob(601L))
                .thenThrow(new FeignException.ServiceUnavailable(
                        "Service unavailable", request, null, null));

        mockMvc.perform(get("/api/v1/analytics/recruiter/me")
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").exists());
    }

    // ── Date filter works ──

    @Test
    void filtersRecruiterAnalyticsByDateRange() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(201L, "Backend Engineer", "Engineering", JobStatusValue.OPEN, 200L)
        ));
        when(applicationServiceClient.getApplicationsByJob(201L)).thenReturn(List.of(
                application(201L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 1, 9, 0), LocalDateTime.of(2026, 4, 1, 9, 0)),
                application(201L, ApplicationStatusValue.INTERVIEW_SCHEDULED, LocalDateTime.of(2026, 4, 12, 12, 0), LocalDateTime.of(2026, 4, 13, 12, 0)),
                application(201L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 18, 15, 0), LocalDateTime.of(2026, 4, 20, 15, 0))
        ));

        mockMvc.perform(get("/api/v1/analytics/recruiter/{recruiterId}", RECRUITER_ID)
                        .param("from", "2026-04-10")
                        .param("to", "2026-04-15")
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-04-10"))
                .andExpect(jsonPath("$.to").value("2026-04-15"))
                .andExpect(jsonPath("$.totalApplications").value(1))
                .andExpect(jsonPath("$.interviewScheduledCount").value(1))
                .andExpect(jsonPath("$.offeredCount").value(0))
                .andExpect(jsonPath("$.viewToApplyRatio").value(0.01));
    }

    @Test
    void rejectsInvalidDateRange() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/recruiter/{recruiterId}", RECRUITER_ID)
                        .param("from", "2026-04-20")
                        .param("to", "2026-04-10")
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("from must be on or before to"));
    }

    // ── Ratio and average time-to-hire calculation ──

    @Test
    void calculatesViewToApplyRatioCorrectly() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(701L, "Data Analyst", "Data", JobStatusValue.OPEN, 100L)
        ));
        when(applicationServiceClient.getApplicationsByJob(701L)).thenReturn(List.of(
                application(701L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 1, 10, 0), LocalDateTime.of(2026, 4, 1, 10, 0)),
                application(701L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 2, 10, 0), LocalDateTime.of(2026, 4, 2, 10, 0)),
                application(701L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 3, 10, 0), LocalDateTime.of(2026, 4, 3, 10, 0)),
                application(701L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 4, 10, 0), LocalDateTime.of(2026, 4, 4, 10, 0)),
                application(701L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 5, 10, 0), LocalDateTime.of(2026, 4, 5, 10, 0))
        ));

        // 5 applications / 100 views = 0.05
        mockMvc.perform(get("/api/v1/analytics/recruiter/me")
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewToApplyRatio").value(0.05))
                .andExpect(jsonPath("$.totalApplications").value(5));
    }

    @Test
    void calculatesAvgTimeToHireFromOfferedApplications() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(801L, "ML Engineer", "AI", JobStatusValue.OPEN, 50L)
        ));
        when(applicationServiceClient.getApplicationsByJob(801L)).thenReturn(List.of(
                // OFFERED: 3 days (April 1 to April 4)
                application(801L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 1, 10, 0), LocalDateTime.of(2026, 4, 4, 10, 0)),
                // OFFERED: 7 days (April 2 to April 9)
                application(801L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 2, 10, 0), LocalDateTime.of(2026, 4, 9, 10, 0)),
                // REJECTED: should NOT count toward avg time to hire
                application(801L, ApplicationStatusValue.REJECTED, LocalDateTime.of(2026, 4, 3, 10, 0), LocalDateTime.of(2026, 4, 6, 10, 0)),
                // APPLIED: should NOT count
                application(801L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 4, 10, 0), LocalDateTime.of(2026, 4, 4, 10, 0))
        ));

        // avgTimeToHire = (3 + 7) / 2 = 5.0 days (only OFFERED applications)
        mockMvc.perform(get("/api/v1/analytics/recruiter/me")
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avgTimeToHireDays").value(5.0))
                .andExpect(jsonPath("$.offeredCount").value(2))
                .andExpect(jsonPath("$.rejectedCount").value(1));
    }

    @Test
    void returnsZeroAvgTimeToHireWhenNoOfferedApplications() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(901L, "Test Job", "Test", JobStatusValue.OPEN, 10L)
        ));
        when(applicationServiceClient.getApplicationsByJob(901L)).thenReturn(List.of(
                application(901L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 1, 10, 0), LocalDateTime.of(2026, 4, 1, 10, 0))
        ));

        mockMvc.perform(get("/api/v1/analytics/recruiter/me")
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avgTimeToHireDays").value(0.0));
    }

    // ── Per-job analytics list ──

    @Test
    void returnsPerJobAnalyticsList() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID)).thenReturn(List.of(
                job(1001L, "Job A", "Engineering", JobStatusValue.OPEN, 40L),
                job(1002L, "Job B", "Design", JobStatusValue.CLOSED, 20L)
        ));
        when(applicationServiceClient.getApplicationsByJob(1001L)).thenReturn(List.of(
                application(1001L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 5, 10, 0), LocalDateTime.of(2026, 4, 5, 10, 0))
        ));
        when(applicationServiceClient.getApplicationsByJob(1002L)).thenReturn(List.of(
                application(1002L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 6, 10, 0), LocalDateTime.of(2026, 4, 10, 10, 0))
        ));

        mockMvc.perform(get("/api/v1/analytics/recruiter/me/jobs")
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].jobId").value(1001))
                .andExpect(jsonPath("$[0].totalApplications").value(1))
                .andExpect(jsonPath("$[1].jobId").value(1002))
                .andExpect(jsonPath("$[1].offeredCount").value(1));
    }

    // ── Helper factories ──

    private UsernamePasswordAuthenticationToken recruiterAuthentication(UUID recruiterId) {
        return new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(recruiterId, "recruiter@hireconnect.com", "RECRUITER"),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_RECRUITER"))
        );
    }

    private UsernamePasswordAuthenticationToken adminAuthentication() {
        return new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(ADMIN_ID, "admin@hireconnect.com", "ADMIN"),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
    }

    private JobClientResponse job(
            Long jobId, String title, String category,
            JobStatusValue status, Long viewCount
    ) {
        return JobClientResponse.builder()
                .jobId(jobId)
                .title(title)
                .category(category)
                .postedBy(RECRUITER_ID)
                .status(status)
                .viewCount(viewCount)
                .postedAt(LocalDateTime.of(2026, 4, 1, 8, 0))
                .build();
    }

    private ApplicationClientResponse application(
            Long jobId, ApplicationStatusValue status,
            LocalDateTime appliedAt, LocalDateTime updatedAt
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
