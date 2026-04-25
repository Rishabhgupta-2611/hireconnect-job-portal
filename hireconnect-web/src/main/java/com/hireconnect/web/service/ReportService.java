package com.hireconnect.web.service;

import com.hireconnect.web.dto.AdminUserDto;
import com.hireconnect.web.dto.AnalyticsDto;
import com.hireconnect.web.dto.JobDto;
import com.hireconnect.web.dto.SubscriptionDto;

import java.util.List;

public interface ReportService {

    byte[] exportPlatformReport(
            AnalyticsDto analytics,
            List<AdminUserDto> users,
            List<JobDto> jobs,
            List<SubscriptionDto> subscriptions
    );
}
