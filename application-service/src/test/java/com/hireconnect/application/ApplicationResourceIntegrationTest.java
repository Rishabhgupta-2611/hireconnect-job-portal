package com.hireconnect.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireconnect.application.client.JobServiceClient;
import com.hireconnect.application.repository.ApplicationRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApplicationResourceIntegrationTest {

    private static final String TEST_SECRET = "test-application-service-jwt-secret-1234567890";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationRepository applicationRepository;

    @MockBean
    private JobServiceClient jobServiceClient;

    @MockBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void setUp() {
        applicationRepository.deleteAll();
    }

    @Test
    void submitApplicationTest() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        long jobId = 101L;

        when(jobServiceClient.getRecruiterIdByJobId(jobId)).thenReturn(recruiterId);

        mockMvc.perform(post("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validApplicationRequest(jobId))))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/v1/applications/")))
                .andExpect(jsonPath("$.jobId").value(jobId))
                .andExpect(jsonPath("$.candidateId").value(candidateId.toString()))
                .andExpect(jsonPath("$.recruiterId").value(recruiterId.toString()))
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.resumeUrl").value("https://cdn.hireconnect.dev/resumes/candidate.pdf"));
    }

    @Test
    void duplicateApplicationRejectionTest() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        long jobId = 102L;

        when(jobServiceClient.getRecruiterIdByJobId(jobId)).thenReturn(recruiterId);

        String payload = objectMapper.writeValueAsString(validApplicationRequest(jobId));

        mockMvc.perform(post("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Candidate has already applied to this job"));
    }

    @Test
    void getOwnApplicationsTest() throws Exception {
        UUID candidateOne = UUID.randomUUID();
        UUID candidateTwo = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();

        when(jobServiceClient.getRecruiterIdByJobId(201L)).thenReturn(recruiterId);
        when(jobServiceClient.getRecruiterIdByJobId(202L)).thenReturn(recruiterId);
        when(jobServiceClient.getRecruiterIdByJobId(203L)).thenReturn(recruiterId);

        submit(candidateOne, 201L, "candidate.one@hireconnect.com");
        submit(candidateOne, 202L, "candidate.one@hireconnect.com");
        submit(candidateTwo, 203L, "candidate.two@hireconnect.com");

        mockMvc.perform(get("/api/v1/applications/candidate/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateOne, "candidate.one@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].candidateId").value(candidateOne.toString()))
                .andExpect(jsonPath("$[1].candidateId").value(candidateOne.toString()));
    }

    @Test
    void withdrawOwnApplicationTest() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        long jobId = 301L;

        when(jobServiceClient.getRecruiterIdByJobId(jobId)).thenReturn(recruiterId);

        UUID applicationId = submit(candidateId, jobId, "withdraw@hireconnect.com");

        mockMvc.perform(patch("/api/v1/applications/{applicationId}/withdraw", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "withdraw@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(applicationId.toString()))
                .andExpect(jsonPath("$.status").value("WITHDRAWN"));
    }

    @Test
    void denyForeignAccessUpdateTest() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID anotherCandidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        UUID anotherRecruiterId = UUID.randomUUID();
        long jobId = 401L;

        when(jobServiceClient.getRecruiterIdByJobId(jobId)).thenReturn(recruiterId);

        UUID applicationId = submit(candidateId, jobId, "owner@hireconnect.com");

        // Foreign candidate cannot view
        mockMvc.perform(get("/api/v1/applications/{applicationId}", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(anotherCandidateId, "intruder@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isForbidden());

        // Foreign candidate cannot withdraw
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/withdraw", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(anotherCandidateId, "intruder@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isForbidden());

        // Foreign recruiter cannot update status
        mockMvc.perform(put("/api/v1/applications/{applicationId}/status", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(anotherRecruiterId, "other.recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "SHORTLISTED"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void statusUpdateTestForRecruiter() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        long jobId = 501L;

        when(jobServiceClient.getRecruiterIdByJobId(jobId)).thenReturn(recruiterId);

        UUID applicationId = submit(candidateId, jobId, "status@hireconnect.com");

        // APPLIED -> SHORTLISTED
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/status", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "SHORTLISTED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHORTLISTED"));

        // SHORTLISTED -> INTERVIEW_SCHEDULED
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/status", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "INTERVIEW_SCHEDULED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEW_SCHEDULED"));

        // INTERVIEW_SCHEDULED -> OFFERED
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/status", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "OFFERED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OFFERED"));
    }

    @Test
    void invalidStatusTransitionTest() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        long jobId = 601L;

        when(jobServiceClient.getRecruiterIdByJobId(jobId)).thenReturn(recruiterId);

        UUID applicationId = submit(candidateId, jobId, "invalid@hireconnect.com");

        // APPLIED -> OFFERED should fail (must go through SHORTLISTED first)
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/status", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "OFFERED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("Invalid status transition")));

        // APPLIED -> INTERVIEW_SCHEDULED should fail
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/status", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "INTERVIEW_SCHEDULED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("Invalid status transition")));

        // Reject it first
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/status", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "REJECTED"))))
                .andExpect(status().isOk());

        // REJECTED -> SHORTLISTED should fail (terminal)
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/status", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "SHORTLISTED"))))
                .andExpect(status().isConflict());
    }

    @Test
    void withdrawTerminalApplicationFails() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        long jobId = 701L;

        when(jobServiceClient.getRecruiterIdByJobId(jobId)).thenReturn(recruiterId);

        UUID applicationId = submit(candidateId, jobId, "terminal@hireconnect.com");

        // Reject the application first
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/status", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "REJECTED"))))
                .andExpect(status().isOk());

        // Candidate tries to withdraw a REJECTED application
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/withdraw", applicationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "terminal@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isConflict());
    }

    @Test
    void unauthorizedAccessTest() throws Exception {
        // No token at all - Spring Security returns 403 for anonymous requests
        mockMvc.perform(get("/api/v1/applications/candidate/me"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validApplicationRequest(999L))))
                .andExpect(status().isForbidden());
    }

    @Test
    void recruiterCannotSubmitApplication() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        long jobId = 801L;

        mockMvc.perform(post("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validApplicationRequest(jobId))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanViewAllApplications() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();

        when(jobServiceClient.getRecruiterIdByJobId(901L)).thenReturn(recruiterId);
        submit(candidateId, 901L, "admin-test@hireconnect.com");

        mockMvc.perform(get("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminId, "admin@hireconnect.com", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void adminCanFilterByStatus() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();

        when(jobServiceClient.getRecruiterIdByJobId(1001L)).thenReturn(recruiterId);
        when(jobServiceClient.getRecruiterIdByJobId(1002L)).thenReturn(recruiterId);

        submit(candidateId, 1001L, "status-filter@hireconnect.com");

        UUID anotherCandidate = UUID.randomUUID();
        UUID appId = submit(anotherCandidate, 1002L, "shortlisted@hireconnect.com");

        // Shortlist one
        mockMvc.perform(patch("/api/v1/applications/{applicationId}/status", appId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "SHORTLISTED"))))
                .andExpect(status().isOk());

        // Admin filters by APPLIED
        mockMvc.perform(get("/api/v1/applications/status/APPLIED")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminId, "admin@hireconnect.com", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("APPLIED"));

        // Admin filters by SHORTLISTED
        mockMvc.perform(get("/api/v1/applications/status/SHORTLISTED")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminId, "admin@hireconnect.com", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("SHORTLISTED"));
    }

    @Test
    void countByJobTest() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        long jobId = 1101L;

        when(jobServiceClient.getRecruiterIdByJobId(jobId)).thenReturn(recruiterId);

        UUID c1 = UUID.randomUUID();
        UUID c2 = UUID.randomUUID();
        submit(c1, jobId, "count1@hireconnect.com");
        submit(c2, jobId, "count2@hireconnect.com");

        mockMvc.perform(get("/api/v1/applications/job/{jobId}/count", jobId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(2));
    }

    private UUID submit(UUID candidateId, long jobId, String email) throws Exception {
        String response = mockMvc.perform(post("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, email, "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validApplicationRequest(jobId))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode body = objectMapper.readTree(response);
        return UUID.fromString(body.get("applicationId").asText());
    }

    private Map<String, Object> validApplicationRequest(long jobId) {
        return Map.of(
                "jobId", jobId,
                "coverLetter", "I would like to contribute to HireConnect with my Spring Boot and microservices experience.",
                "resumeUrl", "https://cdn.hireconnect.dev/resumes/candidate.pdf"
        );
    }

    private String bearerToken(UUID userId, String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + Jwts.builder()
                .setSubject(email)
                .claim("userId", userId.toString())
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
