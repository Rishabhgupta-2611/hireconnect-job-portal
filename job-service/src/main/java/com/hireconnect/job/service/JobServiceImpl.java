package com.hireconnect.job.service;

import com.hireconnect.job.config.AuthenticatedUser;
import com.hireconnect.job.dto.JobRequest;
import com.hireconnect.job.dto.JobResponse;
import com.hireconnect.job.dto.JobSearchRequest;
import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.exception.JobNotFoundException;
import com.hireconnect.job.messaging.JobNotificationProducer;
import com.hireconnect.job.repository.JobRepository;
import com.hireconnect.job.repository.JobSpecifications;
import com.hireconnect.job.util.JobMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JobServiceImpl implements JobService {

    private final JobRepository repository;
    private final JobNotificationProducer notificationProducer;
    private final JobMapper jobMapper;
    private final JobSearchIndexer jobSearchIndexer;

    @Override
    @Transactional
    public JobResponse createJob(UUID recruiterId, JobRequest request) {
        validateSalaryRange(request.getSalaryMin(), request.getSalaryMax());

        Job savedJob = repository.save(jobMapper.toEntity(request, recruiterId));
        jobSearchIndexer.sync(savedJob);
        notificationProducer.sendJobCreated(savedJob.getJobId());
        return jobMapper.toResponse(savedJob);
    }

    @Override
    public List<JobResponse> findJobs(JobSearchRequest request, AuthenticatedUser currentUser) {
        validateSalaryRange(request.getSalaryMin(), request.getSalaryMax());
        JobSearchRequest securedRequest = secureSearchRequest(request, currentUser);

        return repository.findAll(JobSpecifications.withFilters(securedRequest))
                .stream()
                .map(jobMapper::toResponse)
                .toList();
    }

    @Override
    public JobResponse getJobById(Long jobId, AuthenticatedUser currentUser) {
        Job job = findJobById(jobId);

        if (job.getStatus() == JobStatus.DELETED) {
            throw new JobNotFoundException("Job not found with id: " + jobId);
        }
        if (job.getStatus() != JobStatus.OPEN && !isOwner(currentUser, job)) {
            throw new AccessDeniedException("Only the owning recruiter can view this job");
        }

        return jobMapper.toResponse(job);
    }

    @Override
    @Transactional
    public JobResponse updateJob(Long jobId, UUID recruiterId, JobRequest request) {
        validateSalaryRange(request.getSalaryMin(), request.getSalaryMax());

        Job job = findJobById(jobId);
        assertOwnership(job, recruiterId);

        jobMapper.updateEntity(job, request);
        Job updatedJob = repository.save(job);
        jobSearchIndexer.sync(updatedJob);

        return jobMapper.toResponse(updatedJob);
    }

    @Override
    @Transactional
    public void deleteJob(Long jobId, UUID recruiterId) {
        Job job = findJobById(jobId);
        assertOwnership(job, recruiterId);

        job.setStatus(JobStatus.DELETED);
        repository.save(job);
        jobSearchIndexer.delete(jobId);
        notificationProducer.sendJobStatusChanged(jobId, JobStatus.DELETED.name());
    }

    @Override
    @Transactional
    public JobResponse changeStatus(Long jobId, UUID recruiterId, JobStatus status) {
        if (status == JobStatus.DELETED) {
            throw new IllegalArgumentException("Use DELETE /api/v1/jobs/{jobId} to delete a job");
        }

        Job job = findJobById(jobId);
        assertOwnership(job, recruiterId);

        job.setStatus(status);
        Job updatedJob = repository.save(job);
        jobSearchIndexer.sync(updatedJob);
        notificationProducer.sendJobStatusChanged(updatedJob.getJobId(), updatedJob.getStatus().name());

        return jobMapper.toResponse(updatedJob);
    }

    @Override
    public Long getJobViewCount(Long jobId, AuthenticatedUser currentUser) {
        Job job = findJobById(jobId);
        if (job.getStatus() == JobStatus.DELETED) {
            throw new JobNotFoundException("Job not found with id: " + jobId);
        }
        if (job.getStatus() != JobStatus.OPEN && !isOwner(currentUser, job)) {
            throw new AccessDeniedException("Only the owning recruiter can view this job");
        }
        return job.getViewCount() == null ? 0L : job.getViewCount();
    }

    @Override
    public Long getRecruiterJobCount(UUID recruiterId) {
        return repository.countByPostedByAndStatusNot(recruiterId, JobStatus.DELETED);
    }

    @Override
    public Map<String, Long> getTopCategories() {
        Map<String, Long> topCategories = new LinkedHashMap<>();

        List<Job> activeJobs = repository.findAll().stream()
                .filter(job -> job.getStatus() != JobStatus.DELETED)
                .toList();

        List<String> categories = activeJobs.stream()
                .map(Job::getCategory)
                .distinct()
                .toList();

        for (String category : categories) {
            long count = activeJobs.stream()
                    .filter(job -> job.getCategory().equalsIgnoreCase(category))
                    .count();
            topCategories.put(category, count);
        }

        return topCategories;
    }

    @Override
    public Long getRecruiterJobCountByStatus(UUID recruiterId, JobStatus status) {
        return repository.countByPostedByAndStatus(recruiterId, status);
    }

    private Job findJobById(Long jobId) {
        return repository.findById(jobId)
                .orElseThrow(() -> new JobNotFoundException("Job not found with id: " + jobId));
    }

    private void validateSalaryRange(Double salaryMin, Double salaryMax) {
        if (salaryMin != null && salaryMax != null && salaryMin > salaryMax) {
            throw new IllegalArgumentException("salaryMax must be greater than or equal to salaryMin");
        }
    }

    private void assertOwnership(Job job, UUID recruiterId) {
        if (job.getStatus() == JobStatus.DELETED) {
            throw new JobNotFoundException("Job not found with id: " + job.getJobId());
        }
        if (!job.getPostedBy().equals(recruiterId)) {
            throw new AccessDeniedException("You can modify only your own jobs");
        }
    }

    private boolean isOwner(AuthenticatedUser currentUser, Job job) {
        return currentUser != null
                && "RECRUITER".equalsIgnoreCase(currentUser.role())
                && currentUser.userId().equals(job.getPostedBy());
    }

    private JobSearchRequest secureSearchRequest(JobSearchRequest request, AuthenticatedUser currentUser) {
        JobSearchRequest securedRequest = new JobSearchRequest();
        securedRequest.setTitle(request.getTitle());
        securedRequest.setCategory(request.getCategory());
        securedRequest.setLocation(request.getLocation());
        securedRequest.setSalaryMin(request.getSalaryMin());
        securedRequest.setSalaryMax(request.getSalaryMax());
        securedRequest.setExperienceRequired(request.getExperienceRequired());
        securedRequest.setPostedBy(request.getPostedBy());
        securedRequest.setStatus(request.getStatus());

        if (securedRequest.getStatus() == null) {
            if (securedRequest.getPostedBy() == null || !isRecruiterOwner(currentUser, securedRequest.getPostedBy())) {
                securedRequest.setStatus(JobStatus.OPEN);
            }
            return securedRequest;
        }

        if (securedRequest.getStatus() == JobStatus.DELETED) {
            throw new AccessDeniedException("Deleted jobs are not exposed via the API");
        }

        if (securedRequest.getStatus() != JobStatus.OPEN) {
            if (currentUser == null || !"RECRUITER".equalsIgnoreCase(currentUser.role())) {
                throw new AccessDeniedException("Only recruiters can filter non-open jobs");
            }

            if (securedRequest.getPostedBy() == null) {
                securedRequest.setPostedBy(currentUser.userId());
            } else if (!currentUser.userId().equals(securedRequest.getPostedBy())) {
                throw new AccessDeniedException("You can query non-open jobs only for your own recruiter account");
            }
        }

        return securedRequest;
    }

    private boolean isRecruiterOwner(AuthenticatedUser currentUser, UUID recruiterId) {
        return currentUser != null
                && recruiterId != null
                && "RECRUITER".equalsIgnoreCase(currentUser.role())
                && currentUser.userId().equals(recruiterId);
    }
}
