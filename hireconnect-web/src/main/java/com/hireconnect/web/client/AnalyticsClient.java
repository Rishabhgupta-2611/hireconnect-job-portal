package com.hireconnect.web.client;

import com.hireconnect.web.dto.AnalyticsDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(
        name = "analytics-service",
        path = "/api/v1/analytics",
        configuration = com.hireconnect.web.config.FeignConfig.class
)
public interface AnalyticsClient {

    @GetMapping("/recruiter/me")
    AnalyticsDto getRecruiterSummary();

    @GetMapping("/admin")
    AnalyticsDto getPlatformSummary();
}
