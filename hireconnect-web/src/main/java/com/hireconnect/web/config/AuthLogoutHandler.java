package com.hireconnect.web.config;

import com.hireconnect.web.security.WebUserPrincipal;
import com.hireconnect.web.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuthLogoutHandler implements LogoutHandler {

    private final AuthService authService;

    @Override
    public void logout(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) {
        if (authentication == null || !(authentication.getPrincipal() instanceof WebUserPrincipal principal)) {
            return;
        }

        if (principal.getAccessToken() == null || principal.getAccessToken().isBlank()) {
            return;
        }

        try {
            authService.logout(principal.getAccessToken());
        } catch (Exception ignored) {
            // Local session logout should still succeed if auth-service is unavailable.
        }
    }
}
