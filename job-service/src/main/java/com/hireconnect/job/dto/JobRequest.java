package com.hireconnect.job.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.hireconnect.job.enums.JobType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class JobRequest {

    @NotBlank(message = "Job title is required")
    @Size(max = 100, message = "Job title cannot exceed 100 characters")
    private String title;

    @NotBlank(message = "Job category is required")
    @Size(max = 50, message = "Category cannot exceed 50 characters")
    private String category;

    @NotNull(message = "Job type is required")
    private JobType type;

    @NotBlank(message = "Job location is required")
    @Size(max = 100, message = "Location cannot exceed 100 characters")
    private String location;

    @NotNull(message = "salaryMin is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "salaryMin must be greater than 0")
    @JsonAlias("minSalary")
    private Double salaryMin;

    @NotNull(message = "salaryMax is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "salaryMax must be greater than 0")
    @JsonAlias("maxSalary")
    private Double salaryMax;

    @NotNull(message = "Skills are required")
    @Size(min = 1, message = "At least one skill is required")
    @JsonAlias("skillsRequired")
    private List<
            @NotBlank(message = "Skill cannot be blank")
            @Size(max = 50, message = "Skill cannot exceed 50 characters")
            String> skills;

    @NotNull(message = "experienceRequired is required")
    @Min(value = 0, message = "experienceRequired cannot be negative")
    private Integer experienceRequired;

    @NotBlank(message = "Job description is required")
    @Size(min = 20, max = 5000, message = "Description must be between 20 and 5000 characters")
    private String description;

    @Size(max = 150, message = "Company cannot exceed 150 characters")
    private String company;

    @AssertTrue(message = "salaryMax must be greater than or equal to salaryMin")
    public boolean isSalaryRangeValid() {
        return salaryMin == null || salaryMax == null || salaryMax >= salaryMin;
    }
}
