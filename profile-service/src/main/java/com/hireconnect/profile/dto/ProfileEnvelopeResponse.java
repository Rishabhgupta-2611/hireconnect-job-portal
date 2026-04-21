package com.hireconnect.profile.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileEnvelopeResponse {

    private String role;
    private CandidateProfileResponse candidateProfile;
    private RecruiterProfileResponse recruiterProfile;
}
