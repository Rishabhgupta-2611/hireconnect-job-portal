package com.hireconnect.auth.controller;

import com.hireconnect.auth.dto.AuthResponse;
import com.hireconnect.auth.dto.LoginRequest;
import com.hireconnect.auth.dto.RefreshTokenRequest;
import com.hireconnect.auth.dto.SignupRequest;
import com.hireconnect.auth.exception.InvalidCredentialsException;
import com.hireconnect.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthResource {

    private final AuthService service;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody SignupRequest request) {
        AuthResponse response = service.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(service.login(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpServletRequest request) {
        String token = extractBearerToken(request);
        service.logout(token);

        return ResponseEntity.ok("Logged out successfully");
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(service.refreshToken(request.getRefreshToken()));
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
}
