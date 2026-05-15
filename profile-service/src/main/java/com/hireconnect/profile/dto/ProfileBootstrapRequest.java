package com.hireconnect.profile.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProfileBootstrapRequest {

    @NotBlank(message = "Full name is required")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Mobile number is required")
    @Pattern(
            regexp = "^[6-9]\\d{9}$",
            message = "Mobile number must be a valid 10-digit Indian number"
    )
    private String mobile;

    private String location;

    private String bio;

    @Builder.Default
    private List<String> skills = new ArrayList<>();

    private Integer experience;

    @Valid
    @Builder.Default
    private List<AddressDto> addresses = new ArrayList<>();

    @JsonAlias("company")
    private String companyName;

    private String companySize;

    @JsonAlias("headline")
    private String industry;

    @JsonAlias("companyWebsite")
    private String website;

    public CandidateProfileRequest toCandidateRequest() {
        return CandidateProfileRequest.builder()
                .fullName(fullName)
                .email(email)
                .mobile(mobile)
                .location(location)
                .bio(bio)
                .skills(skills == null ? List.of() : skills)
                .experience(experience)
                .addresses(addresses == null ? List.of() : addresses)
                .build();
    }

    public RecruiterProfileRequest toRecruiterRequest() {
        return RecruiterProfileRequest.builder()
                .fullName(fullName)
                .email(email)
                .mobile(mobile)
                .companyName(companyName)
                .companySize(companySize)
                .industry(industry)
                .website(website)
                .officeLocation(location)
                .build();
    }
}
