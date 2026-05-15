package com.hireconnect.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsSummary {

    private UUID recruiterId;

    private Long totalJobs;

    private Long openJobs;

    private Long closedJobs;

    private Long pausedJobs;

    private Long totalApplications;

    private Long appliedCount;

    private Long shortlistedCount;

    private Long interviewScheduledCount;

    private Long offeredCount;

    private Long rejectedCount;

    private Long withdrawnCount;

    private Double avgTimeToHireDays;

    private Double viewToApplyRatio;

    private Map<String, Long> topJobCategories;

    private LocalDate from;

    private LocalDate to;

    private LocalDateTime generatedAt;
}
