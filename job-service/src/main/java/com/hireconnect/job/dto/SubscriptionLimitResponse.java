package com.hireconnect.job.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO mirroring the response from Subscription-Service
 * GET /api/v1/subscriptions/recruiter/{recruiterId}/limits
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionLimitResponse {

    private String plan;
    private String status;
    private Integer jobPostingLimit;
    private boolean unlimitedJobPosting;
    private boolean canPostJob;
}
