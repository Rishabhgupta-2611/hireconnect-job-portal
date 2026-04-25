package com.hireconnect.web.service;

import com.hireconnect.web.dto.AnalyticsDto;

public interface AnalyticsService {

    AnalyticsDto getCurrentRecruiterAnalytics();

    AnalyticsDto getPlatformAnalytics();
}
