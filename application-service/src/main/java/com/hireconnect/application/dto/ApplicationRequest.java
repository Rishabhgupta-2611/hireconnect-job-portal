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

    @jakarta.validation.constraints.NotBlank(message = "Resume URL is required")
    @Size(max = 2048, message = "Resume URL must not exceed 2048 characters")
    private String resumeUrl;
}
