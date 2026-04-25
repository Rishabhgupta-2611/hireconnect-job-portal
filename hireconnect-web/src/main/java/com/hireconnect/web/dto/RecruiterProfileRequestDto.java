package com.hireconnect.web.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RecruiterProfileRequestDto {

    private String fullName;
    private String email;
    private String mobile;
    private String companyName;
    private String companySize;
    private String industry;
    private String website;
    private String officeLocation;
}
