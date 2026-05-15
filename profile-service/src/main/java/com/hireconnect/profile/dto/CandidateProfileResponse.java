package com.hireconnect.profile.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateProfileResponse {

    private UUID profileId;
    private UUID userId;
    private String role;
    private String fullName;
    private String email;
    private String mobile;
    private String location;
    private String bio;
    private List<String> skills;
    private Integer experience;
    private String resumeUrl;
    private String resumeName;
    private List<AddressDto> addresses;
    private boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
