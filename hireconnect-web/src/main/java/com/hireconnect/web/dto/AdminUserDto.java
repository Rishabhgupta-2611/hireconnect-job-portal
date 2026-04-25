package com.hireconnect.web.dto;

import com.hireconnect.web.enums.UserRole;
import com.hireconnect.web.enums.UserStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserDto {

    private UUID userId;
    private UUID profileId;
    private String fullName;
    private String email;
    private String mobile;
    private UserRole role;
    private UserStatus status;
    private boolean active;
    private String companyName;
    private String location;
    private LocalDateTime createdAt;
}
