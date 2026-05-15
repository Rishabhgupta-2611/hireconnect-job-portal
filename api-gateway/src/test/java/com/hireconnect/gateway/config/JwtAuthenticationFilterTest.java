package com.hireconnect.gateway.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void skipsFilteringForPublicAuthRoutes() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(200);
        verifyNoInteractions(jwtService);
    }

    @Test
    void rejectsProtectedRequestsWithoutAnyToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/notifications");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getErrorMessage()).isEqualTo("Missing bearer token");
    }

    @Test
    void rejectsInvalidBearerTokens() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/notifications");
        request.addHeader("Authorization", "Bearer invalid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.validateToken("invalid-token")).thenReturn(false);

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getErrorMessage()).isEqualTo("Invalid or expired token");
        verify(jwtService).validateToken("invalid-token");
    }

    @Test
    void authenticatesRequestsUsingTheAuthorizationHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/notifications");
        request.addHeader("Authorization", "Bearer header-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> forwardedHeader = new AtomicReference<>();

        when(jwtService.validateToken("header-token")).thenReturn(true);
        when(jwtService.extractEmail("header-token")).thenReturn("header@example.com");
        when(jwtService.extractRole("header-token")).thenReturn("ADMIN");

        FilterChain chain = (servletRequest, servletResponse) -> {
            HttpServletRequest httpRequest = (HttpServletRequest) servletRequest;
            forwardedHeader.set(httpRequest.getHeader("Authorization"));
        };

        filter.doFilter(request, response, chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(forwardedHeader.get()).isEqualTo("Bearer header-token");
        assertThat(authentication.getName()).isEqualTo("header@example.com");
        assertThat(authentication.getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void authenticatesRequestsUsingTheAccessTokenCookie() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/notifications");
        request.setCookies(new Cookie("access_token", "cookie-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.validateToken("cookie-token")).thenReturn(true);
        when(jwtService.extractEmail("cookie-token")).thenReturn("cookie@example.com");
        when(jwtService.extractRole("cookie-token")).thenReturn("RECRUITER");

        filter.doFilter(request, response, new MockFilterChain());

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication.getName()).isEqualTo("cookie@example.com");
        assertThat(authentication.getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_RECRUITER");
    }

    @Test
    void rejectsTokensWithMissingClaims() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/notifications");
        request.addHeader("Authorization", "Bearer incomplete-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.validateToken("incomplete-token")).thenReturn(true);
        when(jwtService.extractEmail("incomplete-token")).thenReturn("");
        when(jwtService.extractRole("incomplete-token")).thenReturn("ADMIN");

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getErrorMessage()).isEqualTo("Invalid token claims");
    }
}
