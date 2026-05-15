package com.hireconnect.gateway.config;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getRequestURI();
    return path.startsWith("/api/v1/auth/")
            || path.startsWith("/oauth2/")
            || path.startsWith("/login/")
            || path.equals("/actuator/health")
            || path.startsWith("/error")
            || (path.startsWith("/api/v1/jobs") && "GET".equalsIgnoreCase(request.getMethod()));
}

@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {

    String token = null;
    String authHeader = request.getHeader("Authorization");

    if (authHeader != null && authHeader.startsWith("Bearer ")) {
        token = authHeader.substring(7).trim();
    } else if (request.getCookies() != null) {
        for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
            if ("access_token".equals(cookie.getName())) {
                token = cookie.getValue();
                break;
            }
        }
    }

    if (token == null || token.isEmpty()) {
        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Missing bearer token");
        return;
    }

    if (!jwtService.validateToken(token)) {
        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired token");
        return;
    }

    String email = jwtService.extractEmail(token);
    String role = jwtService.extractRole(token);
    if (!StringUtils.hasText(email) || !StringUtils.hasText(role)) {
        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid token claims");
        return;
    }

    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
            email,
            null,
            List.of(new SimpleGrantedAuthority("ROLE_" + role))
    );

    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
    SecurityContextHolder.getContext().setAuthentication(authentication);

    final String finalToken = token;
    HttpServletRequestWrapper mutatedRequest = new HttpServletRequestWrapper(request) {
        @Override
        public String getHeader(String name) {
            if ("Authorization".equalsIgnoreCase(name)) {
                return "Bearer " + finalToken;
            }
            return super.getHeader(name);
        }

        @Override
        public java.util.Enumeration<String> getHeaders(String name) {
            if ("Authorization".equalsIgnoreCase(name)) {
                return java.util.Collections.enumeration(List.of("Bearer " + finalToken));
            }
            return super.getHeaders(name);
        }

        @Override
        public java.util.Enumeration<String> getHeaderNames() {
            java.util.List<String> names = java.util.Collections.list(super.getHeaderNames());
            if (!names.contains("authorization")) {
                names.add("authorization");
            }
            return java.util.Collections.enumeration(names);
        }
    };

    filterChain.doFilter(mutatedRequest, response);
}
}
