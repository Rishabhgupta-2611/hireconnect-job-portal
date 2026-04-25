package com.hireconnect.web.service;

import com.hireconnect.web.dto.AuthSession;
import com.hireconnect.web.security.WebUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Optional;

public interface UserSessionService {

    void establishSession(AuthSession authSession, HttpServletRequest request);

    void establishSession(String accessToken, String refreshToken, HttpServletRequest request);

    Optional<WebUserPrincipal> getCurrentUser();

    WebUserPrincipal requireCurrentUser();
}
