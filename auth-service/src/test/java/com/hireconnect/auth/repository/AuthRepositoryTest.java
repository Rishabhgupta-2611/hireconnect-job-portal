package com.hireconnect.auth.repository;

import com.hireconnect.auth.entity.Provider;
import com.hireconnect.auth.entity.RefreshToken;
import com.hireconnect.auth.entity.UserCredential;
import com.hireconnect.auth.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:authdb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.properties.hibernate.default_schema=PUBLIC",
        "spring.cloud.compatibility-verifier.enabled=false"
})
class AuthRepositoryTest {

    @Autowired
    private AuthRepository authRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    void repositoryQueriesFindUsersAndRefreshTokens() {
        UUID userId = UUID.randomUUID();
        UserCredential user = authRepository.save(UserCredential.builder()
                .id(userId)
                .email("candidate@hireconnect.com")
                .password("hashed-password")
                .role(UserRole.CANDIDATE)
                .provider(Provider.LOCAL)
                .mobileNumber("9876543210")
                .createdAt(LocalDateTime.now())
                .lastLoginAt(LocalDateTime.now())
                .active(true)
                .build());

        RefreshToken refreshToken = refreshTokenRepository.save(RefreshToken.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .token("hashed-refresh-token")
                .expiryDate(LocalDateTime.now().plusDays(7))
                .build());

        assertThat(authRepository.findByEmail("candidate@hireconnect.com")).contains(user);
        assertThat(authRepository.existsByEmail("candidate@hireconnect.com")).isTrue();
        assertThat(refreshTokenRepository.findByToken("hashed-refresh-token")).contains(refreshToken);

        refreshTokenRepository.deleteByUserId(userId);
        assertThat(refreshTokenRepository.findByToken("hashed-refresh-token")).isEmpty();
    }
}
