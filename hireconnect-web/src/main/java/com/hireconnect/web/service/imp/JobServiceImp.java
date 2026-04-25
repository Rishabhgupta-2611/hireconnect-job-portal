package com.hireconnect.web.service.imp;

import com.hireconnect.web.client.JobClient;
import com.hireconnect.web.dto.JobDto;
import com.hireconnect.web.enums.JobStatus;
import com.hireconnect.web.exception.BadRequestException;
import com.hireconnect.web.exception.ResourceNotFoundException;
import com.hireconnect.web.exception.ServiceUnavailableException;
import com.hireconnect.web.service.JobService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
public class JobServiceImp implements JobService {

    private final JobClient jobClient;

    @Override
    public List<JobDto> getOpenJobs() {
        try {
            return jobClient.findJobs(null, null, null, null);
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load jobs right now.");
        }
    }

    @Override
    public List<JobDto> getAdminJobs() {
        try {
            return jobClient.findJobs(null, null, null, null);
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load jobs right now.");
        }
    }

    @Override
    public JobDto getJobById(Long jobId) {
        try {
            return jobClient.getJobById(jobId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Job not found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load job details.");
        }
    }

    @Override
    public List<JobDto> searchJobs(String title, String category, String location) {
        try {
            return jobClient.searchJobs(title, category, location, null);
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to search jobs right now.");
        }
    }

    @Override
    public List<JobDto> getCurrentRecruiterJobs(JobStatus status) {
        try {
            return jobClient.getMyJobs(status);
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load recruiter jobs.");
        }
    }

    @Override
    public JobDto createJob(JobDto jobDto) {
        try {
            return jobClient.createJob(jobDto);
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("Please correct the job details and try again.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to create the job right now.");
        }
    }

    @Override
    public JobDto updateJob(Long jobId, JobDto jobDto) {
        try {
            return jobClient.updateJob(jobId, jobDto);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Job not found.");
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("Please correct the job details and try again.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to update the job right now.");
        }
    }

    @Override
    public JobDto changeJobStatus(Long jobId, JobStatus status) {
        try {
            return jobClient.changeStatus(jobId, status);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Job not found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to update the job status right now.");
        }
    }

    @Override
    public void deleteJob(Long jobId) {
        try {
            jobClient.deleteJob(jobId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Job not found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to delete the job right now.");
        }
    }

    @Override
    public List<JobDto> getJobsByIds(Collection<Long> jobIds) {
        return jobIds.stream()
                .distinct()
                .map(this::getJobById)
                .toList();
    }
}
