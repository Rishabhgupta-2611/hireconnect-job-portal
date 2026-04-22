package com.hireconnect.interview.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.hireconnect.interview.enums.InterviewMode;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class InterviewRequest {

    @NotNull(message = "Application ID is required")
    private UUID applicationId;

    @NotNull(message = "Scheduled time is required")
    @Future(message = "Interview time must be in the future")
    private LocalDateTime scheduledAt;

    @NotNull(message = "Interview mode is required")
    private InterviewMode mode;

    @JsonAlias("meetLink")
    @Size(max = 2048, message = "Meeting link must be at most 2048 characters")
    private String meetingLink;

    @Size(max = 255, message = "Location must be at most 255 characters")
    private String location;

    @Size(max = 1000, message = "Notes must be at most 1000 characters")
    private String notes;
}
