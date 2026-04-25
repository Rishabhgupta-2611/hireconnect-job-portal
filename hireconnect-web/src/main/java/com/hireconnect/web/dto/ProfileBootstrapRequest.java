package com.hireconnect.web.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class ProfileBootstrapRequest {

    private String fullName;
    private String email;
    private String mobile;
    private String location;
    private String bio;
    private List<String> skills;
    private Integer experience;
    private List<AddressDto> addresses;
    private String companyName;
    private String companySize;
    private String industry;
    private String website;
}
