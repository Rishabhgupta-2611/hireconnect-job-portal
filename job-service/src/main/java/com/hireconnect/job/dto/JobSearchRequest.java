package com.hireconnect.job.dto;

import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.enums.JobType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.util.UUID;

@Data
public class JobSearchRequest {

    private String title;

    private String category;

    private String location;

    private JobType type;

    private String skill;

    @DecimalMin(value = "0.0", inclusive = false, message = "salaryMin must be greater than 0")
    private Double salaryMin;

    @DecimalMin(value = "0.0", inclusive = false, message = "salaryMax must be greater than 0")
    private Double salaryMax;

    @Min(value = 0, message = "experienceRequired cannot be negative")
    private Integer experienceRequired;

    private JobStatus status;

    private UUID postedBy;

    @Min(value = 0, message = "page must be >= 0")
    private Integer page;

    @Min(value = 1, message = "size must be >= 1")
    @Max(value = 100, message = "size must be <= 100")
    private Integer size;

    private String sortBy;

    private String sortDirection;

    @AssertTrue(message = "salaryMax must be greater than or equal to salaryMin")
    public boolean isSalaryRangeValid() {
        return salaryMin == null || salaryMax == null || salaryMax >= salaryMin;
    }
}
