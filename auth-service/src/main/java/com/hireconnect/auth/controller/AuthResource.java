package com.hireconnect.auth.controller;

import com.hireconnect.auth.dto.AuthResponse;
import com.hireconnect.auth.dto.LoginRequest;
import com.hireconnect.auth.dto.RefreshTokenRequest;
import com.hireconnect.auth.dto.SignupRequest;
import com.hireconnect.auth.exception.InvalidCredentialsException;
import com.hireconnect.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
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
    public ResponseEntity<String> logout(@RequestHeader("Authorization") String authorizationHeader) {
        String token = extractBearerToken(authorizationHeader);
        service.logout(token);

        return ResponseEntity.ok("Logged out successfully");
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(service.refreshToken(request.getRefreshToken()));
    }

    @GetMapping("/validate")
    public ResponseEntity<?> validateToken(@RequestHeader(value = "Authorization", required = false) String authorizationHeader) {
        String token = resolveBearerToken(authorizationHeader);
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
    public ResponseEntity<String> extractEmail(@RequestHeader("Authorization") String authorizationHeader) {
        String token = extractBearerToken(authorizationHeader);

        return ResponseEntity.ok(service.extractEmail(token));
    }

    @GetMapping("/extract/role")
    public ResponseEntity<String> extractRole(@RequestHeader("Authorization") String authorizationHeader) {
        String token = extractBearerToken(authorizationHeader);

        return ResponseEntity.ok(service.extractRole(token));
    }

    @GetMapping("/extract/userId")
    public ResponseEntity<String> extractUserId(@RequestHeader("Authorization") String authorizationHeader) {
        String token = extractBearerToken(authorizationHeader);

        return ResponseEntity.ok(service.extractUserId(token));
    }

    private String extractBearerToken(String authorizationHeader) {
        String token = resolveBearerToken(authorizationHeader);
        if (token == null) {
            throw new InvalidCredentialsException("Missing or invalid bearer token");
        }

        return token;
    }

    private String resolveBearerToken(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return null;
        }

        String token = authorizationHeader.substring(7).trim();
        return token.isEmpty() ? null : token;
    }
}
