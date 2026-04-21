package com.hireconnect.profile.dto;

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
public class RecruiterProfileResponse {

    private UUID profileId;
    private UUID userId;
    private String role;
    private String fullName;
    private String email;
    private String mobile;
    private String companyName;
    private String companySize;
    private String industry;
    private String website;
    private String officeLocation;
    private boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
