package com.hireconnect.web.client;

import com.hireconnect.web.dto.JobDto;
import com.hireconnect.web.enums.JobStatus;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(
        name = "job-service",
        path = "/api/v1/jobs",
        configuration = com.hireconnect.web.config.FeignConfig.class
)
public interface JobClient {

    @GetMapping
    List<JobDto> findJobs(
            @RequestParam(name = "title", required = false) String title,
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "location", required = false) String location,
            @RequestParam(name = "status", required = false) JobStatus status
    );

    @GetMapping("/search")
    List<JobDto> searchJobs(
            @RequestParam(name = "title", required = false) String title,
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "location", required = false) String location,
            @RequestParam(name = "status", required = false) JobStatus status
    );

    @GetMapping("/me")
    List<JobDto> getMyJobs(@RequestParam(name = "status", required = false) JobStatus status);

    @GetMapping("/{jobId}")
    JobDto getJobById(@PathVariable("jobId") Long jobId);

    @PostMapping
    JobDto createJob(@RequestBody JobDto request);

    @PutMapping("/{jobId}")
    JobDto updateJob(@PathVariable("jobId") Long jobId, @RequestBody JobDto request);

    @PatchMapping("/{jobId}/status")
    JobDto changeStatus(@PathVariable("jobId") Long jobId, @RequestParam("status") JobStatus status);

    @DeleteMapping("/{jobId}")
    void deleteJob(@PathVariable("jobId") Long jobId);
}
