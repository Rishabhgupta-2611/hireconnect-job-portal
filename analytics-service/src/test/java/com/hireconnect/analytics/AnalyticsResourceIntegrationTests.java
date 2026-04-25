package com.hireconnect.analytics;

import com.hireconnect.analytics.client.ApplicationServiceClient;
import com.hireconnect.analytics.client.JobServiceClient;
import com.hireconnect.analytics.client.dto.ApplicationClientResponse;
import com.hireconnect.analytics.client.dto.JobClientResponse;
import com.hireconnect.analytics.config.AuthenticatedUser;
import com.hireconnect.analytics.model.ApplicationStatusValue;
import com.hireconnect.analytics.model.JobStatusValue;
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

import java.time.LocalDateTime;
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

    @Test
    void returnsRecruiterSummaryMetrics() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID, null)).thenReturn(List.of(
                job(101L, "Java Developer", "Engineering", JobStatusValue.OPEN, 120L, LocalDateTime.of(2026, 4, 1, 10, 0)),
                job(102L, "QA Engineer", "Quality", JobStatusValue.CLOSED, 80L, LocalDateTime.of(2026, 4, 2, 10, 0))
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

    @Test
    void filtersRecruiterAnalyticsByDateRange() throws Exception {
        when(jobServiceClient.getJobsByRecruiter(RECRUITER_ID, null)).thenReturn(List.of(
                job(201L, "Backend Engineer", "Engineering", JobStatusValue.OPEN, 200L, LocalDateTime.of(2026, 4, 1, 10, 0))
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

    @Test
    void rejectsRecruiterAccessToAnotherRecruiterDashboard() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/recruiter/{recruiterId}", OTHER_RECRUITER_ID)
                        .with(authentication(recruiterAuthentication(RECRUITER_ID))))
                .andExpect(status().isForbidden());
    }

    @Test
    void returnsJobDashboardMetrics() throws Exception {
        when(jobServiceClient.getJobById(301L)).thenReturn(
                job(301L, "Product Manager", "Product", JobStatusValue.OPEN, 50L, LocalDateTime.of(2026, 4, 1, 8, 0))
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

    @Test
    void returnsPlatformSummaryForAdmin() throws Exception {
        when(jobServiceClient.getTopCategories()).thenReturn(Map.of(
                "Engineering", 3L,
                "Design", 1L
        ));
        when(jobServiceClient.getOpenJobs()).thenReturn(List.of(
                job(401L, "Frontend Engineer", "Engineering", JobStatusValue.OPEN, 90L, LocalDateTime.of(2026, 4, 1, 8, 0)),
                job(402L, "UX Designer", "Design", JobStatusValue.OPEN, 60L, LocalDateTime.of(2026, 4, 2, 8, 0))
        ));
        when(applicationServiceClient.getAllApplications()).thenReturn(List.of(
                application(401L, ApplicationStatusValue.APPLIED, LocalDateTime.of(2026, 4, 5, 10, 0), LocalDateTime.of(2026, 4, 5, 10, 0)),
                application(401L, ApplicationStatusValue.OFFERED, LocalDateTime.of(2026, 4, 6, 10, 0), LocalDateTime.of(2026, 4, 11, 10, 0)),
                application(999L, ApplicationStatusValue.REJECTED, LocalDateTime.of(2026, 4, 7, 10, 0), LocalDateTime.of(2026, 4, 9, 10, 0))
        ));

        mockMvc.perform(get("/api/v1/analytics/admin")
                        .with(authentication(adminAuthentication())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").value(4))
                .andExpect(jsonPath("$.openJobs").value(2))
                .andExpect(jsonPath("$.totalApplications").value(3))
                .andExpect(jsonPath("$.offeredCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.avgTimeToHireDays").value(5.0))
                .andExpect(jsonPath("$.viewToApplyRatio").value(0.01));
    }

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
            Long jobId,
            String title,
            String category,
            JobStatusValue status,
            Long viewCount,
            LocalDateTime postedAt
    ) {
        return JobClientResponse.builder()
                .jobId(jobId)
                .title(title)
                .category(category)
                .postedBy(RECRUITER_ID)
                .status(status)
                .viewCount(viewCount)
                .postedAt(postedAt)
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
