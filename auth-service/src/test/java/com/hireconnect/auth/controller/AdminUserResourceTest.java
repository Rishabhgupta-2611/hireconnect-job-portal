package com.hireconnect.auth.controller;

import com.hireconnect.auth.config.JwtAuthenticationFilter;
import com.hireconnect.auth.config.JwtService;
import com.hireconnect.auth.config.OAuth2LoginSuccessHandler;
import com.hireconnect.auth.config.SecurityConfig;
import com.hireconnect.auth.dto.AdminUserResponse;
import com.hireconnect.auth.exception.GlobalExceptionHandler;
import com.hireconnect.auth.service.AdminUserService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminUserResource.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "jwt.secret=0123456789012345678901234567890123456789012345678901234567890123",
        "jwt.expiration=3600000"
})
class AdminUserResourceTest {

    private static final String SECRET =
            "0123456789012345678901234567890123456789012345678901234567890123";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminUserService adminUserService;

    @MockitoBean
    private StringRedisTemplate redisTemplate;

    @MockitoBean
    private OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;

    @BeforeEach
    void setUp() {
        when(redisTemplate.hasKey(anyString())).thenReturn(false);
    }

    @Test
    void adminCanListUsers() throws Exception {
        UUID userId = UUID.randomUUID();
        when(adminUserService.getAllUsers()).thenReturn(List.of(AdminUserResponse.builder()
                .userId(userId)
                .email("candidate@hireconnect.com")
                .mobileNumber("9876543210")
                .role("CANDIDATE")
                .active(true)
                .createdAt(LocalDateTime.now())
                .build()));

        mockMvc.perform(get("/api/v1/auth/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("admin@hireconnect.com", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(userId.toString()))
                .andExpect(jsonPath("$[0].role").value("CANDIDATE"));
    }

    @Test
    void recruiterCannotAccessAdminUserEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/auth/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("recruiter@hireconnect.com", "RECRUITER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/auth/admin/users"))
                .andExpect(status().is3xxRedirection());
    }

    private String token(String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        UUID userId = UUID.randomUUID();
        return Jwts.builder()
                .setSubject(email)
                .claim("userId", userId.toString())
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
