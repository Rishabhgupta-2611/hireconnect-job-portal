package com.hireconnect.web.service;

import com.hireconnect.web.dto.JobDto;
import com.hireconnect.web.enums.JobStatus;

import java.util.Collection;
import java.util.List;

public interface JobService {

    List<JobDto> getOpenJobs();

    List<JobDto> getAdminJobs();

    JobDto getJobById(Long jobId);

    List<JobDto> searchJobs(String title, String category, String location);

    List<JobDto> getCurrentRecruiterJobs(JobStatus status);

    JobDto createJob(JobDto jobDto);

    JobDto updateJob(Long jobId, JobDto jobDto);

    JobDto changeJobStatus(Long jobId, JobStatus status);

    void deleteJob(Long jobId);

    List<JobDto> getJobsByIds(Collection<Long> jobIds);
}
