package com.hireconnect.web.client;

import com.hireconnect.web.dto.ApplicationDto;
import com.hireconnect.web.dto.ApplicationRequestDto;
import com.hireconnect.web.dto.ApplicationStatusUpdateRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.UUID;

@FeignClient(
        name = "application-service",
        path = "/api/v1/applications",
        configuration = com.hireconnect.web.config.FeignConfig.class
)
public interface ApplicationClient {

    @PostMapping
    ApplicationDto submitApplication(@RequestBody ApplicationRequestDto request);

    @GetMapping
    List<ApplicationDto> getAllApplications();

    @GetMapping("/candidate/me")
    List<ApplicationDto> getMyApplications();

    @GetMapping("/job/{jobId}")
    List<ApplicationDto> getApplicationsByJob(@PathVariable("jobId") Long jobId);

    @GetMapping("/{applicationId}")
    ApplicationDto getApplicationById(@PathVariable("applicationId") UUID applicationId);

    @PatchMapping("/{applicationId}/status")
    ApplicationDto updateStatus(
            @PathVariable("applicationId") UUID applicationId,
            @RequestBody ApplicationStatusUpdateRequest request
    );
}
