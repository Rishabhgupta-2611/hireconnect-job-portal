package com.hireconnect.web.dto;

import com.hireconnect.web.enums.InterviewMode;
import com.hireconnect.web.enums.InterviewStatus;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class InterviewDto {

    private UUID interviewId;

    @NotNull(message = "Application ID is required")
    private UUID applicationId;

    private UUID candidateId;
    private UUID recruiterId;

    @NotNull(message = "Interview time is required")
    @Future(message = "Interview time must be in the future")
    private LocalDateTime scheduledAt;

    @NotNull(message = "Interview mode is required")
    private InterviewMode mode;

    @Size(max = 2048, message = "Meeting link must be at most 2048 characters")
    private String meetingLink;

    @Size(max = 255, message = "Location must be at most 255 characters")
    private String location;

    @Size(max = 1000, message = "Notes must be at most 1000 characters")
    private String notes;

    private String feedback;
    private InterviewStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private String candidateName;
    private String candidateEmail;
    private String jobTitle;
    private String companyName;
}
