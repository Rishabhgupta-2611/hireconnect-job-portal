package com.hireconnect.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireconnect.notification.message.MessageRepository;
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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MessageResourceIntegrationTest {

    private static final String TEST_SECRET = "test-notification-service-jwt-secret-1234567890";
    private static final String BASE = "/api/v1/notifications/messages";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private MessageRepository messageRepository;

    @MockBean private JavaMailSender javaMailSender;

    @BeforeEach
    void setUp() {
        messageRepository.deleteAll();
    }

    // ── Happy-path: Candidate sends message to Recruiter ──────────────────

    @Test
    void candidateSendsMessageToRecruiter() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();

        mockMvc.perform(post(BASE)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "receiverId", recruiterId.toString(),
                                "content", "Hello, I applied for the Software Engineer role."
                        ))))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString(BASE)))
                .andExpect(jsonPath("$.senderId").value(candidateId.toString()))
                .andExpect(jsonPath("$.receiverId").value(recruiterId.toString()))
                .andExpect(jsonPath("$.content").value("Hello, I applied for the Software Engineer role."))
                .andExpect(jsonPath("$.isRead").value(false))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    // ── Happy-path: Recruiter sends message to Candidate ──────────────────

    @Test
    void recruiterSendsMessageToCandidate() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();

        mockMvc.perform(post(BASE)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "receiverId", candidateId.toString(),
                                "content", "We'd like to schedule an interview with you."
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderId").value(recruiterId.toString()))
                .andExpect(jsonPath("$.receiverId").value(candidateId.toString()))
                .andExpect(jsonPath("$.content").value("We'd like to schedule an interview with you."))
                .andExpect(jsonPath("$.isRead").value(false));
    }

    // ── Happy-path: get own messages ──────────────────────────────────────

    @Test
    void currentUserCanViewOwnMessages() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();

        sendMessage(candidateId, "CANDIDATE", recruiterId, "Message 1");
        sendMessage(recruiterId, "RECRUITER", candidateId, "Reply 1");

        // Candidate sees both (sent + received)
        mockMvc.perform(get(BASE + "/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Recruiter sees both
        mockMvc.perform(get(BASE + "/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    // ── Happy-path: get conversation between two users ────────────────────

    @Test
    void getConversationBetweenTwoUsers() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        UUID otherRecruiterId = UUID.randomUUID();

        sendMessage(candidateId, "CANDIDATE", recruiterId, "Hi recruiter");
        sendMessage(recruiterId, "RECRUITER", candidateId, "Hi candidate");
        sendMessage(candidateId, "CANDIDATE", otherRecruiterId, "Different thread");

        // Conversation between candidate and recruiter should have 2 messages
        mockMvc.perform(get(BASE + "/conversation/{userId}", recruiterId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].content").value("Hi recruiter"))
                .andExpect(jsonPath("$[1].content").value("Hi candidate"));
    }

    // ── Happy-path: mark message as read ──────────────────────────────────

    @Test
    void receiverCanMarkMessageAsRead() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();

        Long messageId = sendMessage(candidateId, "CANDIDATE", recruiterId, "Please read this");

        // Recruiter (receiver) marks as read
        mockMvc.perform(patch(BASE + "/{id}/read", messageId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER")))
                .andExpect(status().isNoContent());

        // Verify it's now read via conversation
        mockMvc.perform(get(BASE + "/conversation/{userId}", candidateId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "recruiter@hireconnect.com", "RECRUITER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isRead").value(true));
    }

    // ── Security: sender cannot mark own message as read ──────────────────

    @Test
    void senderCannotMarkOwnMessageAsRead() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();

        Long messageId = sendMessage(candidateId, "CANDIDATE", recruiterId, "I sent this");

        mockMvc.perform(patch(BASE + "/{id}/read", messageId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isForbidden());
    }

    // ── Security: third-party user cannot read another user's conversation ─

    @Test
    void thirdPartyUserSeesEmptyConversation() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        UUID intruderId = UUID.randomUUID();

        sendMessage(candidateId, "CANDIDATE", recruiterId, "Private msg");

        // Intruder querying conversation with candidate – should return empty
        mockMvc.perform(get(BASE + "/conversation/{userId}", candidateId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(intruderId, "intruder@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ── Security: third-party user /me shows only their own messages ──────

    @Test
    void meEndpointShowsOnlyOwnMessages() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        UUID intruderId = UUID.randomUUID();

        sendMessage(candidateId, "CANDIDATE", recruiterId, "Not for intruder");

        mockMvc.perform(get(BASE + "/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(intruderId, "intruder@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ── Security: unauthenticated access blocked ──────────────────────────

    @Test
    void unauthenticatedAccessBlocked() throws Exception {
        mockMvc.perform(get(BASE + "/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverId\":\"" + UUID.randomUUID() + "\",\"content\":\"test\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ── Security: admin cannot send messages ──────────────────────────────

    @Test
    void adminCannotSendMessages() throws Exception {
        mockMvc.perform(post(BASE)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(UUID.randomUUID(), "admin@hireconnect.com", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "receiverId", UUID.randomUUID().toString(),
                                "content", "Admin should not send"
                        ))))
                .andExpect(status().isForbidden());
    }

    // ── Validation: blank content returns 400 ─────────────────────────────

    @Test
    void blankContentReturns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(UUID.randomUUID(), "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "receiverId", UUID.randomUUID().toString(),
                                "content", ""
                        ))))
                .andExpect(status().isBadRequest());
    }

    // ── Validation: missing receiverId returns 400 ────────────────────────

    @Test
    void missingReceiverIdReturns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(UUID.randomUUID(), "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"missing receiver\"}"))
                .andExpect(status().isBadRequest());
    }

    // ── Validation: missing content returns 400 ───────────────────────────

    @Test
    void missingContentReturns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(UUID.randomUUID(), "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "receiverId", UUID.randomUUID().toString()
                        ))))
                .andExpect(status().isBadRequest());
    }

    // ── Validation: mark non-existent message returns 400 ─────────────────

    @Test
    void markNonExistentMessageReturns400() throws Exception {
        mockMvc.perform(patch(BASE + "/999999/read")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(UUID.randomUUID(), "candidate@hireconnect.com", "CANDIDATE")))
                .andExpect(status().isBadRequest());
    }

    // ── Message with applicationId ────────────────────────────────────────

    @Test
    void sendMessageWithApplicationId() throws Exception {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();

        mockMvc.perform(post(BASE)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(candidateId, "candidate@hireconnect.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "receiverId", recruiterId.toString(),
                                "applicationId", 42,
                                "content", "Regarding my application #42"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.applicationId").value(42))
                .andExpect(jsonPath("$.content").value("Regarding my application #42"));
    }

    // ── Swagger docs include message endpoints ────────────────────────────

    @Test
    void swaggerDocsIncludeMessageEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/notifications/messages']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/notifications/messages/me']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/notifications/messages/conversation/{userId}']").exists());
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  Helpers
    // ═══════════════════════════════════════════════════════════════════════

    private Long sendMessage(UUID senderId, String senderRole, UUID receiverId, String content) throws Exception {
        String response = mockMvc.perform(post(BASE)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(senderId, senderRole.toLowerCase() + "@hireconnect.com", senderRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "receiverId", receiverId.toString(),
                                "content", content
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asLong();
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
