package com.hireconnect.interview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FeedbackUpdateRequest {

    @NotBlank(message = "Feedback is required")
    @Size(max = 2000, message = "Feedback must be at most 2000 characters")
    private String feedback;
}
