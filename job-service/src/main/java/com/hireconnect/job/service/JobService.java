package com.hireconnect.job.service;

import com.hireconnect.job.config.AuthenticatedUser;
import com.hireconnect.job.dto.JobRequest;
import com.hireconnect.job.dto.JobResponse;
import com.hireconnect.job.dto.JobSearchRequest;
import com.hireconnect.job.enums.JobStatus;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface JobService {

    JobResponse createJob(UUID recruiterId, JobRequest request);

    List<JobResponse> findJobs(JobSearchRequest request, AuthenticatedUser currentUser);

    JobResponse getJobById(Long jobId, AuthenticatedUser currentUser);

    JobResponse updateJob(Long jobId, UUID recruiterId, JobRequest request);

    void deleteJob(Long jobId, UUID recruiterId);

    JobResponse changeStatus(Long jobId, UUID recruiterId, JobStatus status);

    Long getJobViewCount(Long jobId, AuthenticatedUser currentUser);

    Long getRecruiterJobCount(UUID recruiterId);

    Map<String, Long> getTopCategories();

    Long getRecruiterJobCountByStatus(UUID recruiterId, JobStatus status);
}
