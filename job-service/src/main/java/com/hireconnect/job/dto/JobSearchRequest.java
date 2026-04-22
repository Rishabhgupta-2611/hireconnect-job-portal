package com.hireconnect.job.dto;

import com.hireconnect.job.enums.JobStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.util.UUID;

@Data
public class JobSearchRequest {

    private String title;

    private String category;

    private String location;

    @DecimalMin(value = "0.0", inclusive = false, message = "salaryMin must be greater than 0")
    private Double salaryMin;

    @DecimalMin(value = "0.0", inclusive = false, message = "salaryMax must be greater than 0")
    private Double salaryMax;

    @Min(value = 0, message = "experienceRequired cannot be negative")
    private Integer experienceRequired;

    private JobStatus status;

    private UUID postedBy;

    @AssertTrue(message = "salaryMax must be greater than or equal to salaryMin")
    public boolean isSalaryRangeValid() {
        return salaryMin == null || salaryMax == null || salaryMax >= salaryMin;
    }
}
