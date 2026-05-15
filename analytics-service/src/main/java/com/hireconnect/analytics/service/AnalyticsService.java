package com.hireconnect.analytics.service;

import com.hireconnect.analytics.config.AuthenticatedUser;
import com.hireconnect.analytics.dto.AnalyticsFilterRequest;
import com.hireconnect.analytics.dto.AnalyticsSummary;
import com.hireconnect.analytics.dto.JobAnalyticsResponse;

import java.util.List;
import java.util.UUID;

public interface AnalyticsService {

    AnalyticsSummary getRecruiterSummary(
            AuthenticatedUser currentUser,
            UUID recruiterId,
            AnalyticsFilterRequest filterRequest
    );

    JobAnalyticsResponse getJobAnalytics(
            AuthenticatedUser currentUser,
            Long jobId,
            AnalyticsFilterRequest filterRequest
    );

    AnalyticsSummary getPlatformSummary(AuthenticatedUser currentUser);

    List<JobAnalyticsResponse> getRecruiterJobAnalyticsList(
            AuthenticatedUser currentUser,
            UUID recruiterId,
            AnalyticsFilterRequest filterRequest
    );
}
