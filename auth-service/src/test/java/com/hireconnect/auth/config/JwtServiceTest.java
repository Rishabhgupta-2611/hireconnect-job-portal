package com.hireconnect.auth.config;

import com.hireconnect.auth.entity.Provider;
import com.hireconnect.auth.entity.UserCredential;
import com.hireconnect.auth.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String TEST_SECRET = "0123456789012345678901234567890123456789012345678901234567890123";

    private final JwtService jwtService = new JwtService();

    @Test
    void generateTokenIncludesExpectedClaimsAndCanBeValidated() {
        ReflectionTestUtils.setField(jwtService, "secret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "expiration", 3_600_000L);

        UUID userId = UUID.randomUUID();
        UserCredential user = UserCredential.builder()
                .id(userId)
                .email("candidate@example.com")
                .password("hashed-password")
                .role(UserRole.CANDIDATE)
                .provider(Provider.LOCAL)
                .createdAt(LocalDateTime.now())
                .active(true)
                .build();

        String token = jwtService.generateToken(user);

        assertThat(jwtService.validateToken(token)).isTrue();
        assertThat(jwtService.extractEmail(token)).isEqualTo("candidate@example.com");
        assertThat(jwtService.extractRole(token)).isEqualTo("CANDIDATE");
        assertThat(jwtService.extractUserId(token)).isEqualTo(userId.toString());
    }

    @Test
    void validateTokenReturnsFalseForExpiredToken() {
        ReflectionTestUtils.setField(jwtService, "secret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "expiration", -1L);

        UserCredential user = UserCredential.builder()
                .id(UUID.randomUUID())
                .email("candidate@example.com")
                .password("hashed-password")
                .role(UserRole.CANDIDATE)
                .provider(Provider.LOCAL)
                .createdAt(LocalDateTime.now())
                .active(true)
                .build();

        String token = jwtService.generateToken(user);

        assertThat(jwtService.validateToken(token)).isFalse();
    }

    @Test
    void getRemainingValidityReturnsPositiveDurationForActiveToken() {
        ReflectionTestUtils.setField(jwtService, "secret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "expiration", 60_000L);

        UserCredential user = UserCredential.builder()
                .id(UUID.randomUUID())
                .email("candidate@example.com")
                .password("hashed-password")
                .role(UserRole.CANDIDATE)
                .provider(Provider.LOCAL)
                .createdAt(LocalDateTime.now())
                .active(true)
                .build();

        String token = jwtService.generateToken(user);

        assertThat(jwtService.getRemainingValidity(token)).isPositive();
    }
}
