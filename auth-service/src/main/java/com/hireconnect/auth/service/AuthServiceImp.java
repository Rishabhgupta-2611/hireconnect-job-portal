package com.hireconnect.auth.service;

import com.hireconnect.auth.client.NotificationClient;
import com.hireconnect.auth.config.JwtService;
import com.hireconnect.auth.dto.AuthResponse;
import com.hireconnect.auth.dto.EmailRequest;
import com.hireconnect.auth.dto.LoginRequest;
import com.hireconnect.auth.dto.SignupRequest;
import com.hireconnect.auth.entity.Provider;
import com.hireconnect.auth.entity.RefreshToken;
import com.hireconnect.auth.entity.UserCredential;
import com.hireconnect.auth.entity.UserRole;
import com.hireconnect.auth.event.UserCreatedEvent;
import com.hireconnect.auth.exception.EmailAlreadyExistsException;
import com.hireconnect.auth.exception.InvalidCredentialsException;
import com.hireconnect.auth.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImp implements AuthService {

    private static final String BLACKLIST_PREFIX = "blacklisted_token:";

    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final StringRedisTemplate redisTemplate;
    private final UserEventPublisher userEventPublisher;
    private final RefreshTokenService refreshTokenService;
    private final NotificationClient notificationClient;

    @Override
    public AuthResponse register(SignupRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (authRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException("Email already registered");
        }

        UserRole parsedRole = parseRole(request.getRole());
        if (parsedRole == UserRole.ADMIN) {
            throw new IllegalArgumentException("Public registration of ADMIN is not allowed");
        }

        UserCredential user = UserCredential.builder()
                .id(UUID.randomUUID())
                .email(email)
                .mobileNumber(request.getMobile())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(parsedRole)
                .provider(Provider.LOCAL)
                .createdAt(LocalDateTime.now())
                .lastLoginAt(LocalDateTime.now())
                .active(true)
                .build();

        user = authRepository.save(user);

        sendWelcomeEmail(user.getEmail(), request.getFullName());
        publishUserCreatedEvent(user);

        String accessToken = jwtService.generateToken(user);
        String refreshToken = refreshTokenService.createRefreshToken(user);

        return AuthResponse.builder()
                .token(accessToken)
                .refreshToken(refreshToken)
                .userId(user.getId().toString())
                .email(user.getEmail())
                .role(user.getRole().name())
                .message("Registration successful")
                .build();
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        UserCredential user = authRepository.findByEmail(email).orElseThrow(() ->
                new InvalidCredentialsException("Invalid email or password"));

        if (!user.isActive()) {
            throw new InvalidCredentialsException("User account is inactive");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        user.setLastLoginAt(LocalDateTime.now());
        authRepository.save(user);

        String accessToken = jwtService.generateToken(user);
        String refreshToken = refreshTokenService.createRefreshToken(user);

        return AuthResponse.builder()
                .token(accessToken)
                .refreshToken(refreshToken)
                .userId(user.getId().toString())
                .email(user.getEmail())
                .role(user.getRole().name())
                .message("Login successful")
                .build();
    }

    @Override
    public void logout(String token) {
        Duration remainingValidity = jwtService.getRemainingValidity(token);
        if (remainingValidity.isZero() || remainingValidity.isNegative()) {
            return;
        }

        redisTemplate.opsForValue().set(
                BLACKLIST_PREFIX + token,
                "LOGGED_OUT",
                remainingValidity
        );
        
        try {
            String userIdStr = jwtService.extractUserId(token);
            if (userIdStr != null && !userIdStr.isEmpty()) {
                refreshTokenService.deleteByUserId(UUID.fromString(userIdStr));
            }
        } catch (Exception e) {
            log.warn("Could not delete refresh token during logout: {}", e.getMessage());
        }
    }

    @Override
    public boolean validateToken(String token) {
        if (Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_PREFIX + token))) {
            return false;
        }

        return jwtService.validateToken(token);
    }

    @Override
    public AuthResponse refreshToken(String refreshToken) {
        RefreshToken storedToken = refreshTokenService.validateRefreshToken(refreshToken);

        UserCredential user = authRepository.findById(storedToken.getUserId()).orElseThrow(() ->
                new InvalidCredentialsException("User not found"));

        String newAccessToken = jwtService.generateToken(user);
        String newRefreshToken = refreshTokenService.createRefreshToken(user);

        return AuthResponse.builder()
                .token(newAccessToken)
                .refreshToken(newRefreshToken)
                .userId(user.getId().toString())
                .email(user.getEmail())
                .role(user.getRole().name())
                .message("Token refreshed successfully")
                .build();
    }

    @Override
    public String extractEmail(String token) {
        return jwtService.extractEmail(token);
    }

    @Override
    public String extractRole(String token) {
        return jwtService.extractRole(token);
    }

    @Override
    public String extractUserId(String token) {
        return jwtService.extractUserId(token);
    }

    private UserRole parseRole(String role) {
        try {
            return UserRole.valueOf(role.trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid role. Allowed values: CANDIDATE, RECRUITER, ADMIN");
        }
    }

    private void sendWelcomeEmail(String email, String fullName) {
        try {
            notificationClient.sendEmail(new EmailRequest(
                    email,
                    "Welcome to HireConnect",
                    "Hi " + fullName + ",\n\n"
                            + "Your HireConnect account has been created successfully.\n"
                            + "You can now log in and start using the platform."
            ));
        } catch (Exception e) {
            log.warn("Welcome email could not be sent to {}: {}", email, e.getMessage());
        }
    }

    private void publishUserCreatedEvent(UserCredential user) {
        try {
            userEventPublisher.publishUserCreatedEvent(
                    UserCreatedEvent.builder()
                            .userId(user.getId())
                            .email(user.getEmail())
                            .role(user.getRole().name())
                            .mobileNumber(user.getMobileNumber())
                            .build()
            );
        } catch (Exception e) {
            log.warn("User-created event could not be published for {}: {}", user.getId(), e.getMessage());
        }
    }
}
