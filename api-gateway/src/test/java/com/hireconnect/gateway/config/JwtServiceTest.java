package com.hireconnect.gateway.config;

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

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "0123456789012345678901234567890123456789012345678901234567890123";

    private JwtService jwtService;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
        signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void validateTokenReturnsTrueForNonExpiredTokens() {
        String token = createToken(Instant.now().plusSeconds(300));

        assertThat(jwtService.validateToken(token)).isTrue();
    }

    @Test
    void validateTokenReturnsFalseForExpiredOrMalformedTokens() {
        String expiredToken = createToken(Instant.now().minusSeconds(300));

        assertThat(jwtService.validateToken(expiredToken)).isFalse();
        assertThat(jwtService.validateToken("not-a-token")).isFalse();
    }

    @Test
    void extractsEmailAndRoleClaimsFromTheToken() {
        String token = createToken(Instant.now().plusSeconds(300));

        assertThat(jwtService.extractEmail(token)).isEqualTo("gateway-user@example.com");
        assertThat(jwtService.extractRole(token)).isEqualTo("ADMIN");
    }

    private String createToken(Instant expiresAt) {
        return Jwts.builder()
                .setSubject("gateway-user@example.com")
                .claim("role", "ADMIN")
                .setExpiration(Date.from(expiresAt))
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }
}
