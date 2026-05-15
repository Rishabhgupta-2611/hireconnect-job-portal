package com.hireconnect.profile.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String SECRET = "profile-service-jwt-secret-profile-service-jwt-secret-123456";

    private final JwtService jwtService = new JwtService();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
    }

    @Test
    void extractClaimsFromValidToken() {
        UUID userId = UUID.randomUUID();
        String token = token(userId, "candidate@hireconnect.com", "CANDIDATE", 3_600_000L);

        assertEquals("candidate@hireconnect.com", jwtService.extractEmail(token));
        assertEquals("CANDIDATE", jwtService.extractRole(token));
        assertEquals(userId, jwtService.extractUserId(token));
        assertTrue(jwtService.validateToken(token));
    }

    @Test
    void validateTokenReturnsFalseWhenExpired() {
        String token = token(UUID.randomUUID(), "candidate@hireconnect.com", "CANDIDATE", -1_000L);

        assertFalse(jwtService.validateToken(token));
    }

    @Test
    void extractUserIdRejectsMissingClaim() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .setSubject("candidate@hireconnect.com")
                .claim("role", "CANDIDATE")
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3_600_000L))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> jwtService.extractUserId(token));
        assertEquals("JWT token does not contain a userId claim", exception.getMessage());
    }

    @Test
    void validateTokenReturnsFalseForMalformedInput() {
        assertFalse(jwtService.validateToken("not-a-jwt"));
    }

    private String token(UUID userId, String email, String role, long validityMillis) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject(email)
                .claim("userId", userId.toString())
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + validityMillis))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
