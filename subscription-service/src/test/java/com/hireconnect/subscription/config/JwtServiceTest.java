package com.hireconnect.subscription.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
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
            "u7K9vX2qP8sL3mN5zR1bW4hT6yQ0cD9fJkL8pA2sE5gH7uV3nM1xC6zB4wY9tF0r";

    private final JwtService jwtService = new JwtService();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
    }

    @Test
    void extractsClaimsFromValidToken() {
        UUID userId = UUID.randomUUID();
        String token = token(userId, "recruiter@hireconnect.test", "RECRUITER", 3600);

        assertThat(jwtService.extractUsername(token)).isEqualTo("recruiter@hireconnect.test");
        assertThat(jwtService.extractRole(token)).isEqualTo("RECRUITER");
        assertThat(jwtService.extractUserId(token)).isEqualTo(userId);
        assertThat(jwtService.isTokenValid(token)).isTrue();
    }

    @Test
    void returnsFalseForExpiredToken() {
        String token = token(UUID.randomUUID(), "expired@hireconnect.test", "RECRUITER", -60);

        assertThat(jwtService.isTokenValid(token)).isFalse();
    }

    @Test
    void throwsWhenUserIdClaimIsMissing() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();
        String token = Jwts.builder()
                .setSubject("candidate@hireconnect.test")
                .claim("role", "CANDIDATE")
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(600)))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();

        assertThatThrownBy(() -> jwtService.extractUserId(token))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("JWT token does not contain a userId claim");
    }

    private String token(UUID userId, String subject, String role, long expiresInSeconds) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();

        return Jwts.builder()
                .setSubject(subject)
                .claim("userId", userId.toString())
                .claim("role", role)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(expiresInSeconds)))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
