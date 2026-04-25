package com.hireconnect.analytics.client;

import com.hireconnect.analytics.client.dto.JobClientResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@FeignClient(
        name = "job-service",
        path = "/api/v1/jobs"
)
public interface JobServiceClient {

    @GetMapping
    List<JobClientResponse> getOpenJobs();

    @GetMapping("/{jobId}")
    JobClientResponse getJobById(@PathVariable("jobId") Long jobId);

    @GetMapping("/recruiter/{recruiterId}")
    List<JobClientResponse> getJobsByRecruiter(
            @PathVariable("recruiterId") UUID recruiterId,
            @RequestParam(name = "status", required = false) String status
    );

    @GetMapping("/categories/top")
    Map<String, Long> getTopCategories();
}
