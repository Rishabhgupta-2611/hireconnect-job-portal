package com.hireconnect.web.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthSession {

    private String token;
    private String refreshToken;
    private String userId;
    private String email;
    private String role;
    private String message;
}
