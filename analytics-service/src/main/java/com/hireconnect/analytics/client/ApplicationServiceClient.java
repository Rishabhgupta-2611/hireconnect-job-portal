package com.hireconnect.analytics.client;

import com.hireconnect.analytics.client.dto.ApplicationClientResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(
        name = "application-service",
        path = "/api/v1/applications"
)
public interface ApplicationServiceClient {

    @GetMapping
    List<ApplicationClientResponse> getAllApplications();

    @GetMapping("/job/{jobId}")
    List<ApplicationClientResponse> getApplicationsByJob(@PathVariable("jobId") Long jobId);
}
