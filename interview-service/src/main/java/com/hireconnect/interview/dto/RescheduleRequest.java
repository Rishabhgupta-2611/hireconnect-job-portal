package com.hireconnect.interview.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RescheduleRequest {

    @JsonAlias("newDateTime")
    @NotNull(message = "New interview time is required")
    @Future(message = "Rescheduled interview time must be in the future")
    private LocalDateTime newScheduledAt;
}
