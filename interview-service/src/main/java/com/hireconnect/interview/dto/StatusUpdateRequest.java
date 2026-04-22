package com.hireconnect.interview.dto;

import com.hireconnect.interview.enums.InterviewStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StatusUpdateRequest {

    @NotNull(message = "Interview status is required")
    private InterviewStatus status;
}
