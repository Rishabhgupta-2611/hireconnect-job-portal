package com.hireconnect.auth.service;

import com.hireconnect.auth.entity.Provider;
import com.hireconnect.auth.entity.RefreshToken;
import com.hireconnect.auth.entity.UserCredential;
import com.hireconnect.auth.entity.UserRole;
import com.hireconnect.auth.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    void createRefreshTokenStoresHashAndReturnsRawTokenOnlyOnce() {
        RefreshTokenService service = new RefreshTokenService(refreshTokenRepository);
        UserCredential user = UserCredential.builder()
                .id(UUID.randomUUID())
                .email("candidate@example.com")
                .password("hashed-password")
                .role(UserRole.CANDIDATE)
                .provider(Provider.LOCAL)
                .createdAt(LocalDateTime.now())
                .active(true)
                .build();

        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        String rawToken = service.createRefreshToken(user);

        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).deleteByUserId(user.getId());
        verify(refreshTokenRepository).save(tokenCaptor.capture());

        RefreshToken storedToken = tokenCaptor.getValue();
        assertThat(rawToken).isNotBlank();
        assertThat(storedToken.getToken()).isNotEqualTo(rawToken);
        assertThat(storedToken.getUserId()).isEqualTo(user.getId());
    }

    @Test
    void validateRefreshTokenLooksUpHashedToken() {
        RefreshTokenService service = new RefreshTokenService(refreshTokenRepository);
        RefreshToken storedToken = RefreshToken.builder()
                .id(UUID.randomUUID())
                .token("hashed-token")
                .userId(UUID.randomUUID())
                .expiryDate(LocalDateTime.now().plusDays(7))
                .build();

        when(refreshTokenRepository.findByToken(any(String.class))).thenReturn(Optional.of(storedToken));

        RefreshToken result = service.validateRefreshToken("raw-token");

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(refreshTokenRepository).findByToken(hashCaptor.capture());

        assertThat(hashCaptor.getValue()).isNotEqualTo("raw-token");
        assertThat(result).isSameAs(storedToken);
    }
}
