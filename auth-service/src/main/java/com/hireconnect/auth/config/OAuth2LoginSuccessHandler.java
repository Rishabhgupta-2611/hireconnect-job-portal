package com.hireconnect.auth.config;

import com.hireconnect.auth.entity.Provider;
import com.hireconnect.auth.entity.UserCredential;
import com.hireconnect.auth.entity.UserRole;
import com.hireconnect.auth.repository.AuthRepository;
import com.hireconnect.auth.service.RefreshTokenService;
import io.jsonwebtoken.lang.Collections;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final AuthRepository authRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    @Value("${app.frontend-url:http://localhost:4200}")
    private String frontendUrl;

    @Value("${app.security.cookie-secure:false}")
    private boolean secureCookie;

    @Value("${jwt.expiration}")
    private long jwtExpirationMillis;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        OAuth2User oauthUser = (OAuth2User) authentication.getPrincipal();

        String extractedEmail = oauthUser.getAttribute("email");

        if (extractedEmail == null) {
            Map<String, Object> attributes = oauthUser.getAttributes();

            if (!Collections.isEmpty(attributes) && attributes.containsKey("login")) {
                extractedEmail = attributes.get("login") + "@github.oauth";
            }
        }

        if (extractedEmail == null || extractedEmail.isBlank()) {
            throw new ServletException("GitHub account did not provide an email or login");
        }

        final String email = extractedEmail;

        UserCredential user = authRepository.findByEmail(email)
                .orElseGet(() -> {
                    UserCredential newUser = UserCredential.builder()
                            .id(UUID.randomUUID())
                            .email(email)
                            .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                            .role(UserRole.CANDIDATE)
                            .provider(Provider.GITHUB)
                            .createdAt(LocalDateTime.now())
                            .active(true)
                            .build();
                    return authRepository.save(newUser);
        });

        String accessToken = jwtService.generateToken(user);
        String refreshToken = refreshTokenService.createRefreshToken(user);

        String redirectUrl = frontendUrl + "/auth/callback";

        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("access_token", accessToken, jwtExpirationMillis / 1000).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("refresh_token", refreshToken, 7 * 24 * 60 * 60).toString());
        response.sendRedirect(redirectUrl + "?login=success");
    }

    private ResponseCookie buildCookie(String name, String value, long maxAgeSeconds) {
        // Determine SameSite policy based on deployment environment
        String sameSitePolicy = determineSameSitePolicy();
        
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite(sameSitePolicy)
                .path("/")
                .maxAge(maxAgeSeconds)
                .build();
    }

    private String determineSameSitePolicy() {
        // For cross-domain deployment, use "None" when secure cookies are enabled
        // For local development, use "Lax" when secure cookies are disabled
        if (secureCookie) {
            return "None"; // Production: cross-domain requires SameSite=None with Secure=true
        } else {
            return "Lax"; // Development: localhost works with SameSite=Lax
        }
    }
}
