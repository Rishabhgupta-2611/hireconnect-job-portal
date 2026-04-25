package com.hireconnect.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireconnect.notification.config.NotificationConsumer;
import com.hireconnect.notification.repository.NotificationRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationResourceIntegrationTest {

    private static final String TEST_SECRET = "test-notification-service-jwt-secret-1234567890";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationConsumer notificationConsumer;

    @MockBean
    private JavaMailSender javaMailSender;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
    }

    @Test
    void createSendNotificationTest() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(UUID.randomUUID(), "admin@hireconnect.com", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userId", userId,
                                "type", "CANDIDATE_ALERT",
                                "channel", "IN_APP",
                                "title", "Profile Reminder",
                                "message", "Complete your HireConnect profile to improve visibility."
                        ))))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, org.hamcrest.Matchers.containsString("/api/v1/notifications/")))
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.type").value("CANDIDATE_ALERT"))
                .andExpect(jsonPath("$.channel").value("IN_APP"))
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.read").value(false));
    }

    @Test
    void swaggerApiDocsEndpointWorksTest() throws Exception {
        mockMvc.perform(get("/v3/api-docs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer definitely-invalid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths['/api/v1/notifications/me']").exists());
    }

    @Test
    void swaggerUiLoadsTest() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer definitely-invalid-token"))
                .andExpect(status().isOk());
    }

    @Test
    void getOwnNotificationsTest() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();

        createNotification(userId, "First Alert");
        createNotification(userId, "Second Alert");
        createNotification(otherUserId, "Other User Alert");

        mockMvc.perform(get("/api/v1/notifications/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId, "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].userId").value(userId.toString()))
                .andExpect(jsonPath("$[1].userId").value(userId.toString()));
    }

    @Test
    void markReadAndStatusUpdateTest() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID notificationId = createNotification(userId, "Read Me");

        mockMvc.perform(patch("/api/v1/notifications/{notificationId}/read", notificationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId, "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        String emailResponse = mockMvc.perform(post("/api/v1/notifications/email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userId", userId,
                                "to", "candidate@hireconnect.com",
                                "subject", "Welcome to HireConnect",
                                "body", "Your account is ready.",
                                "type", "SYSTEM_ALERT"
                        ))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("SKIPPED"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        UUID emailNotificationId = UUID.fromString(objectMapper.readTree(emailResponse).get("notificationId").asText());

        mockMvc.perform(patch("/api/v1/notifications/{notificationId}/status", emailNotificationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(UUID.randomUUID(), "admin@hireconnect.com", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "PENDING"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void denyForeignAccessTest() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID intruderId = UUID.randomUUID();
        UUID notificationId = createNotification(ownerId, "Private Alert");

        mockMvc.perform(get("/api/v1/notifications/{notificationId}", notificationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(intruderId, "intruder@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/notifications/{notificationId}/read", notificationId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(intruderId, "intruder@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void denyUnauthenticatedAccessTest() throws Exception {
        mockMvc.perform(get("/api/v1/notifications/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void eventConsumerTest() {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();

        notificationConsumer.consumeApplicationEvent(
                Map.of(
                        "candidateId", candidateId.toString(),
                        "recruiterId", recruiterId.toString(),
                        "jobId", 1001L
                ),
                "application.submitted"
        );

        notificationConsumer.consumeInterviewEvent(
                Map.of(
                        "candidateId", candidateId.toString(),
                        "message", "Interview scheduled for tomorrow at 10:00 AM."
                ),
                "interview.scheduled"
        );

        org.assertj.core.api.Assertions.assertThat(notificationRepository.findAll())
                .hasSize(2)
                .extracting(notification -> notification.getTitle())
                .containsExactlyInAnyOrder("New Application Submitted", "Interview Scheduled");
    }

    private UUID createNotification(UUID userId, String title) throws Exception {
        String response = mockMvc.perform(post("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(UUID.randomUUID(), "admin@hireconnect.com", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userId", userId,
                                "type", "CANDIDATE_ALERT",
                                "channel", "IN_APP",
                                "title", title,
                                "message", "Notification for " + title
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode body = objectMapper.readTree(response);
        return UUID.fromString(body.get("notificationId").asText());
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
