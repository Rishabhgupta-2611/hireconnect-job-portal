package com.hireconnect.analytics.client.dto;

import com.hireconnect.analytics.model.ApplicationStatusValue;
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
public class ApplicationClientResponse {

    private UUID applicationId;
    private Long jobId;
    private UUID candidateId;
    private UUID recruiterId;
    private LocalDateTime appliedAt;
    private LocalDateTime updatedAt;
    private ApplicationStatusValue status;
    private String coverLetter;
    private String resumeUrl;
}
