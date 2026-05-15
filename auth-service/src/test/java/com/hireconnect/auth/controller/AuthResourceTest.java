package com.hireconnect.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireconnect.auth.config.JwtAuthenticationFilter;
import com.hireconnect.auth.dto.AuthResponse;
import com.hireconnect.auth.dto.SignupRequest;
import com.hireconnect.auth.exception.GlobalExceptionHandler;
import com.hireconnect.auth.service.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthResource.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@TestPropertySource(properties = {
        "jwt.expiration=3600000",
        "app.security.cookie-secure=false",
        "app.frontend-url=http://localhost:4200"
})
class AuthResourceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void registerReturnsCreatedBodyAndSetsCookies() throws Exception {
        SignupRequest request = new SignupRequest();
        request.setEmail("candidate@hireconnect.com");
        request.setPassword("StrongPass123");
        request.setMobile("9876543210");
        request.setFullName("Candidate User");
        request.setRole("CANDIDATE");

        when(authService.register(any(SignupRequest.class))).thenReturn(AuthResponse.builder()
                .token("access-token")
                .refreshToken("refresh-token")
                .email(request.getEmail())
                .role("CANDIDATE")
                .message("Registration successful")
                .build());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("access-token"))
                .andExpect(header().stringValues(
                        HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.hasItems(
                                org.hamcrest.Matchers.containsString("access_token=access-token"),
                                org.hamcrest.Matchers.containsString("refresh_token=refresh-token")
                        )
                ));
    }

    @Test
    void loginRejectsInvalidPayload() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "invalid-email",
                                  "password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("email: Enter a valid email address")));
    }

    @Test
    void refreshUsesCookieWhenRequestBodyMissing() throws Exception {
        when(authService.refreshToken("cookie-refresh-token")).thenReturn(AuthResponse.builder()
                .token("new-access-token")
                .refreshToken("new-refresh-token")
                .message("Token refreshed successfully")
                .build());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie("refresh_token", "cookie-refresh-token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("new-access-token"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("access_token=new-access-token")));
    }

    @Test
    void validateReturnsUnauthorizedWhenTokenMissing() throws Exception {
        mockMvc.perform(get("/api/v1/auth/validate"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$").value(false));
    }

    @Test
    void validateReturnsUserDetailsForValidToken() throws Exception {
        when(authService.validateToken("valid-token")).thenReturn(true);
        when(authService.extractEmail("valid-token")).thenReturn("admin@hireconnect.com");
        when(authService.extractRole("valid-token")).thenReturn("ADMIN");
        when(authService.extractUserId("valid-token")).thenReturn("11111111-1111-1111-1111-111111111111");

        mockMvc.perform(get("/api/v1/auth/validate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@hireconnect.com"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.userId").value("11111111-1111-1111-1111-111111111111"));
    }

    @Test
    void logoutRequiresBearerToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid Credentials"));
    }
}
