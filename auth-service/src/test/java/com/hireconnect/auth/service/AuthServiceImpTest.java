package com.hireconnect.auth.service;

import com.hireconnect.auth.client.NotificationClient;
import com.hireconnect.auth.config.JwtService;
import com.hireconnect.auth.dto.EmailRequest;
import com.hireconnect.auth.dto.LoginRequest;
import com.hireconnect.auth.dto.SignupRequest;
import com.hireconnect.auth.entity.Provider;
import com.hireconnect.auth.entity.UserCredential;
import com.hireconnect.auth.entity.UserRole;
import com.hireconnect.auth.event.UserCreatedEvent;
import com.hireconnect.auth.exception.EmailAlreadyExistsException;
import com.hireconnect.auth.exception.InvalidCredentialsException;
import com.hireconnect.auth.repository.AuthRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImpTest {

    @Mock
    private AuthRepository authRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private UserEventPublisher userEventPublisher;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private NotificationClient notificationClient;

    private AuthServiceImp authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImp(
                authRepository,
                passwordEncoder,
                jwtService,
                redisTemplate,
                userEventPublisher,
                refreshTokenService,
                notificationClient
        );
    }

    @Test
    void registerCreatesHashedUserAndReturnsTokens() {
        SignupRequest request = new SignupRequest();
        request.setEmail("candidate@example.com");
        request.setPassword("StrongPass123");
        request.setMobile("9876543210");
        request.setFullName("Candidate User");
        request.setRole("candidate");

        when(authRepository.existsByEmail("candidate@example.com")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123")).thenReturn("hashed-password");
        when(authRepository.save(any(UserCredential.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any(UserCredential.class))).thenReturn("access-token");
        when(refreshTokenService.createRefreshToken(any(UserCredential.class))).thenReturn("refresh-token");

        var response = authService.register(request);

        ArgumentCaptor<UserCredential> userCaptor = ArgumentCaptor.forClass(UserCredential.class);
        verify(authRepository).save(userCaptor.capture());

        UserCredential savedUser = userCaptor.getValue();
        assertThat(savedUser.getEmail()).isEqualTo("candidate@example.com");
        assertThat(savedUser.getPassword()).isEqualTo("hashed-password");
        assertThat(savedUser.getRole()).isEqualTo(UserRole.CANDIDATE);
        assertThat(savedUser.getProvider()).isEqualTo(Provider.LOCAL);
        assertThat(savedUser.isActive()).isTrue();

        assertThat(response.getToken()).isEqualTo("access-token");
        assertThat(response.getRefreshToken()).isEqualTo("refresh-token");
        assertThat(response.getRole()).isEqualTo("CANDIDATE");

        verify(notificationClient).sendEmail(any(EmailRequest.class));
        verify(userEventPublisher).publishUserCreatedEvent(any(UserCreatedEvent.class));
    }

    @Test
    void registerRejectsExistingEmail() {
        SignupRequest request = new SignupRequest();
        request.setEmail("candidate@example.com");

        when(authRepository.existsByEmail("candidate@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(EmailAlreadyExistsException.class);

        verify(authRepository, never()).save(any(UserCredential.class));
    }

    @Test
    void loginRejectsWrongPassword() {
        LoginRequest request = new LoginRequest();
        request.setEmail("candidate@example.com");
        request.setPassword("wrong-password");

        UserCredential user = UserCredential.builder()
                .id(UUID.randomUUID())
                .email("candidate@example.com")
                .password("hashed-password")
                .role(UserRole.CANDIDATE)
                .provider(Provider.LOCAL)
                .createdAt(LocalDateTime.now())
                .active(true)
                .build();

        when(authRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(jwtService, never()).generateToken(any(UserCredential.class));
    }
}
