package com.hireconnect.analytics.dto;

import com.hireconnect.analytics.model.JobStatusValue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobAnalyticsResponse {

    private Long jobId;
    private String title;
    private String category;
    private JobStatusValue status;
    private Long viewCount;
    private Long totalApplications;
    private Long appliedCount;
    private Long shortlistedCount;
    private Long interviewScheduledCount;
    private Long offeredCount;
    private Long rejectedCount;
    private Long withdrawnCount;
    private Double avgTimeToHireDays;
    private Double viewToApplyRatio;
    private LocalDate from;
    private LocalDate to;
    private LocalDateTime generatedAt;
}
