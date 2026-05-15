package com.hireconnect.subscription;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireconnect.subscription.entity.Invoice;
import com.hireconnect.subscription.entity.Subscription;
import com.hireconnect.subscription.repository.InvoiceRepository;
import com.hireconnect.subscription.repository.SubscriptionRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SubscriptionResourceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void setUp() {
        invoiceRepository.deleteAll();
        subscriptionRepository.deleteAll();
    }

    @Test
    void listPlansReturnsExpectedTiers() throws Exception {
        mockMvc.perform(get("/api/v1/subscriptions/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].plan", is("FREE")))
                .andExpect(jsonPath("$[1].plan", is("PROFESSIONAL")))
                .andExpect(jsonPath("$[2].plan", is("ENTERPRISE")));
    }

    @Test
    void swaggerEndpointsAreAccessibleWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
    }

    @Test
    void recruiterCanCreateSubscriptionAndReadOwnCurrentSubscription() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        String token = bearerToken(recruiterId, "RECRUITER");

        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "plan", "PROFESSIONAL",
                                "paymentMode", "CARD"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.plan", is("PROFESSIONAL")))
                .andExpect(jsonPath("$.status", is("ACTIVE")))
                .andExpect(jsonPath("$.billingCycle", is("MONTHLY")));

        mockMvc.perform(get("/api/v1/subscriptions/me")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recruiterId", is(recruiterId.toString())))
                .andExpect(jsonPath("$.jobPostingLimit", is(20)));

        mockMvc.perform(get("/api/v1/invoices/me")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].plan", is("PROFESSIONAL")))
                .andExpect(jsonPath("$[0].paymentStatus", is("COMPLETED")));
    }

    @Test
    void creatingSubscriptionWithoutPlanReturnsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", bearerToken(UUID.randomUUID(), "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("paymentMode", "CARD"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Validation Failed")))
                .andExpect(jsonPath("$.messages.plan", is("Subscription plan is required")));
    }

    @Test
    void protectedEndpointsRejectRequestsWithoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/subscriptions/me"))
                .andExpect(status().isForbidden());
    }

    @Test
    void creatingSecondActiveSubscriptionReturnsConflict() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        String token = bearerToken(recruiterId, "RECRUITER");
        String requestBody = objectMapper.writeValueAsString(Map.of(
                "plan", "PROFESSIONAL",
                "paymentMode", "CARD"
        ));

        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is(
                        "Recruiter already has an active subscription. Use the change-plan endpoint to upgrade or downgrade."
                )));
    }

    @Test
    void recruiterCanUpgradeAndCancelSubscription() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        String token = bearerToken(recruiterId, "RECRUITER");

        Subscription initialSubscription = subscriptionRepository.save(
                Subscription.builder()
                        .recruiterId(recruiterId)
                        .plan(com.hireconnect.subscription.enums.SubscriptionPlan.PROFESSIONAL)
                        .startDate(java.time.LocalDate.now())
                        .endDate(java.time.LocalDate.now().plusMonths(1))
                        .status(com.hireconnect.subscription.enums.SubscriptionStatus.ACTIVE)
                        .amountPaid(new java.math.BigDecimal("999.00"))
                        .build()
        );

        invoiceRepository.save(
                Invoice.builder()
                        .subscriptionId(initialSubscription.getSubscriptionId())
                        .recruiterId(recruiterId)
                        .plan(com.hireconnect.subscription.enums.SubscriptionPlan.PROFESSIONAL)
                        .amount(new java.math.BigDecimal("999.00"))
                        .paymentDate(java.time.LocalDateTime.now())
                        .paymentMode(com.hireconnect.subscription.enums.PaymentMode.CARD)
                        .paymentStatus(com.hireconnect.subscription.enums.PaymentStatus.COMPLETED)
                        .transactionId("TXN-SEED-" + UUID.randomUUID())
                        .currency("INR")
                        .build()
        );

        String upgradeRequest = objectMapper.writeValueAsString(Map.of(
                "plan", "ENTERPRISE",
                "paymentMode", "WALLET"
        ));

        mockMvc.perform(patch("/api/v1/subscriptions/{subscriptionId}/plan", initialSubscription.getSubscriptionId())
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(upgradeRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan", is("ENTERPRISE")))
                .andExpect(jsonPath("$.unlimitedJobPosting", is(true)));

        Subscription activeSubscription = subscriptionRepository.findAll()
                .stream()
                .filter(Subscription::isActive)
                .findFirst()
                .orElseThrow();

        mockMvc.perform(patch("/api/v1/subscriptions/{subscriptionId}/cancel", activeSubscription.getSubscriptionId())
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CANCELLED")));
    }

    @Test
    void recruiterCannotReadAnotherRecruitersSubscriptionHistory() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID otherRecruiterId = UUID.randomUUID();

        subscriptionRepository.save(
                Subscription.builder()
                        .recruiterId(ownerId)
                        .plan(com.hireconnect.subscription.enums.SubscriptionPlan.FREE)
                        .startDate(java.time.LocalDate.now())
                        .endDate(java.time.LocalDate.now().plusMonths(1))
                        .status(com.hireconnect.subscription.enums.SubscriptionStatus.ACTIVE)
                        .amountPaid(new java.math.BigDecimal("0.00"))
                        .build()
        );

        mockMvc.perform(get("/api/v1/subscriptions/recruiter/{recruiterId}", ownerId)
                        .header("Authorization", bearerToken(otherRecruiterId, "RECRUITER")))
                .andExpect(status().isForbidden());
    }

    private String bearerToken(UUID userId, String role) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();

        return "Bearer " + Jwts.builder()
                .setSubject(role.toLowerCase() + "@hireconnect.test")
                .claim("userId", userId.toString())
                .claim("role", role)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(3600)))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
