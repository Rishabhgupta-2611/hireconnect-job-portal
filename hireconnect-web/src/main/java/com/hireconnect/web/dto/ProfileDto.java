package com.hireconnect.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hireconnect.web.enums.UserRole;
import com.hireconnect.web.enums.UserStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProfileDto {

    private UUID profileId;
    private UUID userId;
    private UserRole role;
    private UserStatus status;
    private boolean active;

    private String fullName;
    private String email;
    private String mobile;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private String location;
    private String bio;
    @Builder.Default
    private List<String> skills = new ArrayList<>();
    private Integer experience;
    private String resumeUrl;
    private String resumeName;
    @Builder.Default
    private List<AddressDto> addresses = new ArrayList<>();

    private String companyName;
    private String companySize;
    private String industry;
    private String website;
    private String officeLocation;
}
