package com.hireconnect.web.dto;

import com.hireconnect.web.enums.ApplicationStatus;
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
public class ApplicationDto {

    private UUID applicationId;
    private Long jobId;
    private UUID candidateId;
    private UUID recruiterId;
    private LocalDateTime appliedAt;
    private LocalDateTime updatedAt;
    private ApplicationStatus status;
    private String coverLetter;
    private String resumeUrl;

    private String candidateName;
    private String candidateEmail;
    private String jobTitle;
    private String companyName;
    private String location;
}
