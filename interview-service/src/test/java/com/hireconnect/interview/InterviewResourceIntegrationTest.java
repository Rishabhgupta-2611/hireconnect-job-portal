package com.hireconnect.interview;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireconnect.interview.client.ApplicationServiceClient;
import com.hireconnect.interview.dto.ApplicationSummary;
import com.hireconnect.interview.enums.ApplicationStatus;
import com.hireconnect.interview.enums.InterviewMode;
import com.hireconnect.interview.repository.InterviewRepository;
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
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InterviewResourceIntegrationTest {

    private static final String TEST_SECRET = "test-interview-service-jwt-secret-1234567890";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InterviewRepository interviewRepository;

    @MockBean
    private ApplicationServiceClient applicationServiceClient;

    @MockBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void setUp() {
        interviewRepository.deleteAll();
    }

    @Test
    void scheduleInterviewTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();

        stubApplication(applicationId, candidateId, recruiterId, ApplicationStatus.SHORTLISTED);

        mockMvc.perform(post("/api/v1/interviews")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validInterviewRequest(applicationId, 2))))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/v1/interviews/")))
                .andExpect(jsonPath("$.applicationId").value(applicationId.toString()))
                .andExpect(jsonPath("$.candidateId").value(candidateId.toString()))
                .andExpect(jsonPath("$.recruiterId").value(recruiterId.toString()))
                .andExpect(jsonPath("$.mode").value("ONLINE"))
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.meetingLink").value("https://meet.hireconnect.dev/interviews/" + applicationId));
    }

    @Test
    void getOwnInterviewsTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateOne = UUID.randomUUID();
        UUID candidateTwo = UUID.randomUUID();

        UUID appOne = UUID.randomUUID();
        UUID appTwo = UUID.randomUUID();
        UUID appThree = UUID.randomUUID();

        stubApplication(appOne, candidateOne, recruiterId, ApplicationStatus.SHORTLISTED);
        stubApplication(appTwo, candidateOne, recruiterId, ApplicationStatus.SHORTLISTED);
        stubApplication(appThree, candidateTwo, recruiterId, ApplicationStatus.SHORTLISTED);

        schedule(appOne, recruiterId, 2);
        schedule(appTwo, recruiterId, 3);
        schedule(appThree, recruiterId, 4);

        mockMvc.perform(get("/api/v1/interviews/candidate/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateOne, "candidate.one@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].candidateId").value(candidateOne.toString()))
                .andExpect(jsonPath("$[1].candidateId").value(candidateOne.toString()));
    }

    @Test
    void candidateCanConfirmOwnInterviewTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();

        stubApplication(applicationId, candidateId, recruiterId, ApplicationStatus.SHORTLISTED);
        UUID interviewId = schedule(applicationId, recruiterId, 2);

        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/confirm", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interviewId").value(interviewId.toString()))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void completeInterviewTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();

        stubApplication(applicationId, candidateId, recruiterId, ApplicationStatus.SHORTLISTED);
        UUID interviewId = schedule(applicationId, recruiterId, 2);

        // Confirm first (SCHEDULED → CONFIRMED)
        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/confirm", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk());

        // Then complete (CONFIRMED → COMPLETED)
        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/complete", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void addUpdateFeedbackTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();

        stubApplication(applicationId, candidateId, recruiterId, ApplicationStatus.SHORTLISTED);
        UUID interviewId = schedule(applicationId, recruiterId, 2);
        confirmAndComplete(interviewId, candidateId, recruiterId);

        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/feedback", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feedback",
                                "Candidate demonstrated strong Spring Boot, JPA, and microservices fundamentals."
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.feedback").value(
                        "Candidate demonstrated strong Spring Boot, JPA, and microservices fundamentals."
                ));
    }

    @Test
    void denyForeignAccessUpdateTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID otherRecruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID otherCandidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();

        stubApplication(applicationId, candidateId, recruiterId, ApplicationStatus.SHORTLISTED);
        UUID interviewId = schedule(applicationId, recruiterId, 2);

        mockMvc.perform(get("/api/v1/interviews/{interviewId}", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(otherCandidateId, "intruder@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/complete", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(otherRecruiterId, "other.recruiter@hireconnect.com", "RECRUITER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/feedback", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("feedback", "Unauthorized"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void rescheduleTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();

        stubApplication(applicationId, candidateId, recruiterId, ApplicationStatus.SHORTLISTED);
        UUID interviewId = schedule(applicationId, recruiterId, 2);
        LocalDateTime rescheduledAt = LocalDateTime.now().plusDays(5).truncatedTo(ChronoUnit.SECONDS);

        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/reschedule", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("newScheduledAt", rescheduledAt))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESCHEDULED"))
                .andExpect(jsonPath("$.scheduledAt").value(rescheduledAt.toString()));
    }

    @Test
    void cancelInterviewTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();

        stubApplication(applicationId, candidateId, recruiterId, ApplicationStatus.SHORTLISTED);
        UUID interviewId = schedule(applicationId, recruiterId, 2);

        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/cancel", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void adminGetAllInterviewsTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        stubApplication(applicationId, candidateId, recruiterId, ApplicationStatus.SHORTLISTED);
        schedule(applicationId, recruiterId, 2);

        mockMvc.perform(get("/api/v1/interviews/admin/all")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminId, "admin@hireconnect.com", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void adminFilterByStatusTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        stubApplication(applicationId, candidateId, recruiterId, ApplicationStatus.SHORTLISTED);
        schedule(applicationId, recruiterId, 2);

        mockMvc.perform(get("/api/v1/interviews/status/SCHEDULED")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminId, "admin@hireconnect.com", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("SCHEDULED"));
    }

    private void stubApplication(
            UUID applicationId,
            UUID candidateId,
            UUID recruiterId,
            ApplicationStatus status
    ) {
        when(applicationServiceClient.getApplicationById(applicationId))
                .thenReturn(new ApplicationSummary(applicationId, 1001L, candidateId, recruiterId, status));
        doNothing().when(applicationServiceClient)
                .updateStatus(eq(applicationId), any());
    }

    private UUID schedule(UUID applicationId, UUID recruiterId, int daysFromNow) throws Exception {
        String response = mockMvc.perform(post("/api/v1/interviews")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validInterviewRequest(applicationId, daysFromNow))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode body = objectMapper.readTree(response);
        return UUID.fromString(body.get("interviewId").asText());
    }

    private void confirmAndComplete(UUID interviewId, UUID candidateId, UUID recruiterId) throws Exception {
        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/confirm", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/interviews/{interviewId}/complete", interviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER")))
                .andExpect(status().isOk());
    }

    private Map<String, Object> validInterviewRequest(UUID applicationId, int daysFromNow) {
        LocalDateTime scheduledAt = LocalDateTime.now().plusDays(daysFromNow).truncatedTo(ChronoUnit.SECONDS);
        return Map.of(
                "applicationId", applicationId,
                "scheduledAt", scheduledAt,
                "mode", InterviewMode.ONLINE.name(),
                "meetingLink", "https://meet.hireconnect.dev/interviews/" + applicationId,
                "notes", "Technical interview covering Spring Boot, JPA, and microservices."
        );
    }

    private String bearerToken(UUID userId, String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + Jwts.builder()
                .setSubject(email)
                .claim("userId", userId.toString())
                .claim("role", role)
                .setIssuedAt(new java.util.Date())
                .setExpiration(new java.util.Date(System.currentTimeMillis() + 3600000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
