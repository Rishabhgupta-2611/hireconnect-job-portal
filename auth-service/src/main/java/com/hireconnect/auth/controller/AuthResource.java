package com.hireconnect.auth.controller;

import com.hireconnect.auth.dto.AuthResponse;
import com.hireconnect.auth.dto.LoginRequest;
import com.hireconnect.auth.dto.RefreshTokenRequest;
import com.hireconnect.auth.dto.SignupRequest;
import com.hireconnect.auth.exception.InvalidCredentialsException;
import com.hireconnect.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthResource {

    private final AuthService service;

    @Value("${app.security.cookie-secure:false}")
    private boolean secureCookie;

    @Value("${app.frontend-url:http://localhost:4200}")
    private String frontendUrl;

    @Value("${jwt.expiration}")
    private long jwtExpirationMillis;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody SignupRequest request, HttpServletResponse response) {
        AuthResponse authResponse = service.register(request);
        
        // Set HttpOnly cookies
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("access_token", authResponse.getToken(), jwtExpirationMillis / 1000).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("refresh_token", authResponse.getRefreshToken(), 7 * 24 * 60 * 60).toString());
        
        return ResponseEntity.status(HttpStatus.CREATED).body(authResponse);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthResponse authResponse = service.login(request);
        
        // Set HttpOnly cookies
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("access_token", authResponse.getToken(), jwtExpirationMillis / 1000).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("refresh_token", authResponse.getRefreshToken(), 7 * 24 * 60 * 60).toString());
        
        return ResponseEntity.ok(authResponse);
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = extractBearerToken(request);
        service.logout(token);

        // Clear cookies
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("access_token", "", 0).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("refresh_token", "", 0).toString());

        return ResponseEntity.ok("Logged out successfully");
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@RequestBody(required = false) RefreshTokenRequest request, HttpServletRequest httpRequest, HttpServletResponse response) {
        String refreshToken = null;
        
        // Try to get refresh token from request body (legacy flow)
        if (request != null && request.getRefreshToken() != null) {
            refreshToken = request.getRefreshToken();
        } else {
            // Try to get refresh token from cookie (new flow)
            if (httpRequest.getCookies() != null) {
                for (jakarta.servlet.http.Cookie cookie : httpRequest.getCookies()) {
                    if ("refresh_token".equals(cookie.getName())) {
                        refreshToken = cookie.getValue();
                        break;
                    }
                }
            }
        }
        
        if (refreshToken == null) {
            throw new InvalidCredentialsException("Refresh token is required");
        }
        
        AuthResponse authResponse = service.refreshToken(refreshToken);
        
        // Set HttpOnly cookies
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("access_token", authResponse.getToken(), jwtExpirationMillis / 1000).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("refresh_token", authResponse.getRefreshToken(), 7 * 24 * 60 * 60).toString());
        
        return ResponseEntity.ok(authResponse);
    }

    @GetMapping("/validate")
    @Hidden
    public ResponseEntity<?> validateToken(HttpServletRequest request) {
        String token = resolveBearerToken(request);
        if (token == null) {
            return ResponseEntity.status(401).body(false);
        }

        boolean isValid = service.validateToken(token);
        if (!isValid) {
            return ResponseEntity.status(401).body(false);
        }

        AuthResponse userDetails = AuthResponse.builder()
                .email(service.extractEmail(token))
                .role(service.extractRole(token))
                .userId(service.extractUserId(token))
                .build();

        return ResponseEntity.ok(userDetails);
    }

    @GetMapping("/extract/email")
    @Hidden
    public ResponseEntity<String> extractEmail(HttpServletRequest request) {
        String token = extractBearerToken(request);
        return ResponseEntity.ok(service.extractEmail(token));
    }

    @GetMapping("/extract/role")
    @Hidden
    public ResponseEntity<String> extractRole(HttpServletRequest request) {
        String token = extractBearerToken(request);
        return ResponseEntity.ok(service.extractRole(token));
    }

    @GetMapping("/extract/userId")
    @Hidden
    public ResponseEntity<String> extractUserId(HttpServletRequest request) {
        String token = extractBearerToken(request);
        return ResponseEntity.ok(service.extractUserId(token));
    }

    private String extractBearerToken(HttpServletRequest request) {
        String token = resolveBearerToken(request);
        if (token == null) {
            throw new InvalidCredentialsException("Missing or invalid bearer token");
        }

        return token;
    }

    private String resolveBearerToken(HttpServletRequest request) {
        String authorizationHeader = request.getHeader("Authorization");
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7).trim();
            if (!token.isEmpty()) return token;
        }
        
        if (request.getCookies() != null) {
            for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
                if ("access_token".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        
        return null;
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
