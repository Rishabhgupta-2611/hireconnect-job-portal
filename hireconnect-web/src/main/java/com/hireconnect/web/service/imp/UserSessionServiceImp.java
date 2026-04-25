package com.hireconnect.web.service.imp;

import com.hireconnect.web.dto.AuthSession;
import com.hireconnect.web.exception.UnauthorizedException;
import com.hireconnect.web.security.WebUserPrincipal;
import com.hireconnect.web.service.AuthService;
import com.hireconnect.web.service.UserSessionService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserSessionServiceImp implements UserSessionService {

    private final AuthService authService;

    @Override
    public void establishSession(AuthSession authSession, HttpServletRequest request) {
        WebUserPrincipal principal = WebUserPrincipal.builder()
                .userId(UUID.fromString(authSession.getUserId()))
                .email(authSession.getEmail())
                .role(authSession.getRole())
                .accessToken(authSession.getToken())
                .refreshToken(authSession.getRefreshToken())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.getAuthorities()
                );

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        request.getSession(true).setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context
        );
    }

    @Override
    public void establishSession(String accessToken, String refreshToken, HttpServletRequest request) {
        AuthSession validatedSession = authService.validate(accessToken);
        validatedSession.setToken(accessToken);
        validatedSession.setRefreshToken(refreshToken);
        establishSession(validatedSession, request);
    }

    @Override
    public Optional<WebUserPrincipal> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !(authentication.getPrincipal() instanceof WebUserPrincipal principal)) {
            return Optional.empty();
        }

        return Optional.of(principal);
    }

    @Override
    public WebUserPrincipal requireCurrentUser() {
        return getCurrentUser()
                .orElseThrow(() -> new UnauthorizedException("You need to sign in to continue."));
    }
}
