package com.hireconnect.analytics.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET =
            "6uL8vN4qR2xT9mK5pC7wD1fH3sA0yB8eJ4rZ6tV2nM9qP5kL7cX1dF3hG8sW0y";

    private final JwtService jwtService = new JwtService();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
    }

    @Test
    void extractsEmailRoleAndUserIdFromValidToken() {
        UUID userId = UUID.randomUUID();
        String token = token(userId, "recruiter@hireconnect.test", "RECRUITER", 3600);

        assertThat(jwtService.extractEmail(token)).isEqualTo("recruiter@hireconnect.test");
        assertThat(jwtService.extractRole(token)).isEqualTo("RECRUITER");
        assertThat(jwtService.extractUserId(token)).isEqualTo(userId);
        assertThat(jwtService.validateToken(token)).isTrue();
    }

    @Test
    void returnsFalseForExpiredToken() {
        assertThat(jwtService.validateToken(token(UUID.randomUUID(), "expired@hireconnect.test", "RECRUITER", -60)))
                .isFalse();
    }

    @Test
    void throwsWhenUserIdClaimMissing() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();
        String token = Jwts.builder()
                .subject("admin@hireconnect.test")
                .claim("role", "ADMIN")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(600)))
                .signWith(key)
                .compact();

        assertThatThrownBy(() -> jwtService.extractUserId(token))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("JWT token does not contain a userId claim");
    }

    private String token(UUID userId, String subject, String role, long expiresInSeconds) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();

        return Jwts.builder()
                .subject(subject)
                .claim("userId", userId.toString())
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expiresInSeconds)))
                .signWith(key)
                .compact();
    }
}
