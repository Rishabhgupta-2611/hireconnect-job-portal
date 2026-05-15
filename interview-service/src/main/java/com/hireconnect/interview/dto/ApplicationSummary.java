package com.hireconnect.interview.dto;

import com.hireconnect.interview.enums.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationSummary {

    private UUID applicationId;
    private Long jobId;
    private UUID candidateId;
    private UUID recruiterId;
    private ApplicationStatus status;
}
