package com.hireconnect.job.config;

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

    private static final String SECRET = "job-service-jwt-secret-job-service-jwt-secret-1234567890";

    private final JwtService jwtService = new JwtService();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
    }

    @Test
    void extractsClaimsFromValidToken() {
        UUID userId = UUID.randomUUID();
        String token = token(userId, "recruiter@hireconnect.com", "RECRUITER", 3_600_000L);

        assertEquals("recruiter@hireconnect.com", jwtService.extractUsername(token));
        assertEquals("RECRUITER", jwtService.extractRole(token));
        assertEquals(userId, jwtService.extractUserId(token));
        assertTrue(jwtService.isTokenValid(token));
    }

    @Test
    void expiredTokenIsInvalid() {
        String token = token(UUID.randomUUID(), "recruiter@hireconnect.com", "RECRUITER", -1_000L);

        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void missingUserIdClaimThrowsMeaningfulError() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .setSubject("recruiter@hireconnect.com")
                .claim("role", "RECRUITER")
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3_600_000L))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> jwtService.extractUserId(token));
        assertEquals("JWT token does not contain a userId claim", exception.getMessage());
    }

    @Test
    void malformedTokenIsRejected() {
        assertFalse(jwtService.isTokenValid("not-a-token"));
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
