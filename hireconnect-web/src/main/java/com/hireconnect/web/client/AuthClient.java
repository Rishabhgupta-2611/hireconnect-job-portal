package com.hireconnect.web.client;

import com.hireconnect.web.dto.AuthSession;
import com.hireconnect.web.dto.AuthSignupRequest;
import com.hireconnect.web.dto.AdminUserDto;
import com.hireconnect.web.dto.LoginRequest;
import com.hireconnect.web.dto.RefreshTokenRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;
import java.util.UUID;

@FeignClient(
        name = "auth-service",
        path = "/api/v1/auth"
)
public interface AuthClient {

    @PostMapping("/login")
    AuthSession login(@RequestBody LoginRequest request);

    @PostMapping("/register")
    AuthSession register(@RequestBody AuthSignupRequest request);

    @PostMapping("/refresh")
    AuthSession refresh(@RequestBody RefreshTokenRequest request);

    @GetMapping("/validate")
    AuthSession validate(@RequestHeader("Authorization") String authorization);

    @PostMapping("/logout")
    void logout(@RequestHeader("Authorization") String authorization);

    @GetMapping("/admin/users")
    List<AdminUserDto> getAllUsers();

    @PatchMapping("/admin/users/{userId}/suspend")
    AdminUserDto suspendUser(@PathVariable("userId") UUID userId);
}
