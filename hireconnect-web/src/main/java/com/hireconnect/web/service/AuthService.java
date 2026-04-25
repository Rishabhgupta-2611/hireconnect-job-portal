package com.hireconnect.web.service;

import com.hireconnect.web.dto.AuthSession;
import com.hireconnect.web.dto.LoginRequest;
import com.hireconnect.web.dto.RegisterRequest;

public interface AuthService {

    AuthSession login(LoginRequest request);

    AuthSession register(RegisterRequest request);

    AuthSession refreshToken(String refreshToken);

    AuthSession validate(String token);

    void logout(String token);
}
