package com.hireconnect.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ApplicationRequest {

    @NotNull(message = "Job ID is required")
    @Positive(message = "Job ID must be positive")
    private Long jobId;

    @Size(max = 5000, message = "Cover letter must not exceed 5000 characters")
    private String coverLetter;

    // Resume URL is now optional — if not provided, it will be auto-filled
    // from the candidate's profile during application submission.
    @Size(max = 2048, message = "Resume URL must not exceed 2048 characters")
    private String resumeUrl;
}
