package com.hireconnect.web.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.hireconnect.web.enums.JobStatus;
import com.hireconnect.web.enums.JobType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobDto {

    private Long jobId;
    private UUID postedBy;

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

    @NotNull(message = "Minimum salary is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Minimum salary must be greater than 0")
    @JsonAlias("salaryMin")
    private Double minSalary;

    @NotNull(message = "Maximum salary is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Maximum salary must be greater than 0")
    @JsonAlias("salaryMax")
    private Double maxSalary;

    @Builder.Default
    @JsonAlias("skillsRequired")
    private List<String> skills = new ArrayList<>();

    @NotNull(message = "Experience is required")
    @Min(value = 0, message = "Experience cannot be negative")
    private Integer experienceRequired;

    @NotBlank(message = "Description is required")
    @Size(min = 20, max = 5000, message = "Description must be between 20 and 5000 characters")
    private String description;

    @Size(max = 150, message = "Company cannot exceed 150 characters")
    @JsonAlias("companyName")
    private String company;

    private JobStatus status;
    private LocalDateTime postedAt;
    private Long viewCount;

    @AssertTrue(message = "Maximum salary must be greater than or equal to minimum salary")
    public boolean isSalaryRangeValid() {
        return minSalary == null || maxSalary == null || maxSalary >= minSalary;
    }
}
