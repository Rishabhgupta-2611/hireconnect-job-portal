package com.hireconnect.web.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileEnvelopeDto {

    private String role;
    private ProfileDto candidateProfile;
    private ProfileDto recruiterProfile;
}
