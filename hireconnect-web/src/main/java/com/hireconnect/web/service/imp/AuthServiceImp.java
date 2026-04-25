package com.hireconnect.web.service.imp;

import com.hireconnect.web.client.AuthClient;
import com.hireconnect.web.dto.AuthSession;
import com.hireconnect.web.dto.AuthSignupRequest;
import com.hireconnect.web.dto.LoginRequest;
import com.hireconnect.web.dto.RefreshTokenRequest;
import com.hireconnect.web.dto.RegisterRequest;
import com.hireconnect.web.exception.BadRequestException;
import com.hireconnect.web.exception.ServiceUnavailableException;
import com.hireconnect.web.exception.UnauthorizedException;
import com.hireconnect.web.service.AuthService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthServiceImp implements AuthService {

    private final AuthClient authClient;

    @Override
    public AuthSession login(LoginRequest request) {
        try {
            return authClient.login(request);
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("Invalid email or password.");
        } catch (FeignException.Unauthorized ex) {
            throw new UnauthorizedException("Invalid email or password.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to connect to authentication service.");
        }
    }

    @Override
    public AuthSession register(RegisterRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Password and confirm password do not match.");
        }

        try {
            return authClient.register(
                    AuthSignupRequest.builder()
                            .email(request.getEmail())
                            .password(request.getPassword())
                            .mobile(request.getMobileNumber())
                            .fullName(request.getFullName())
                            .role(request.getRole())
                            .build()
            );
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("Registration failed. Please check your details.");
        } catch (FeignException.Conflict ex) {
            throw new BadRequestException("An account with this email already exists.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to connect to authentication service.");
        }
    }

    @Override
    public AuthSession refreshToken(String refreshToken) {
        try {
            return authClient.refresh(new RefreshTokenRequest(refreshToken));
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to refresh the current session.");
        }
    }

    @Override
    public AuthSession validate(String token) {
        try {
            return authClient.validate("Bearer " + token);
        } catch (FeignException.Unauthorized ex) {
            throw new UnauthorizedException("Your session has expired. Please sign in again.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to validate the current session.");
        }
    }

    @Override
    public void logout(String token) {
        try {
            authClient.logout("Bearer " + token);
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to logout right now.");
        }
    }
}
