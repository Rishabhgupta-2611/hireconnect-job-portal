package com.hireconnect.web.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AuthSignupRequest {

    private String email;
    private String password;
    private String mobile;
    private String fullName;
    private String role;
}
