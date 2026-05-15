package com.hireconnect.job.service;

import com.hireconnect.job.client.SubscriptionServiceClient;
import com.hireconnect.job.config.AuthenticatedUser;
import com.hireconnect.job.dto.JobRequest;
import com.hireconnect.job.dto.JobResponse;
import com.hireconnect.job.dto.JobSearchRequest;
import com.hireconnect.job.dto.PagedJobResponse;
import com.hireconnect.job.dto.SubscriptionLimitResponse;
import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.exception.IllegalStatusTransitionException;
import com.hireconnect.job.exception.JobNotFoundException;
import com.hireconnect.job.exception.SubscriptionLimitExceededException;
import com.hireconnect.job.messaging.JobNotificationProducer;
import com.hireconnect.job.repository.JobRepository;
import com.hireconnect.job.repository.JobSpecifications;
import com.hireconnect.job.util.JobMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    private final SubscriptionServiceClient subscriptionServiceClient;

    /** Valid status transitions: key = from, value = allowed targets */
    private static final Map<JobStatus, Set<JobStatus>> ALLOWED_TRANSITIONS = Map.of(
            JobStatus.OPEN, EnumSet.of(JobStatus.PAUSED, JobStatus.CLOSED),
            JobStatus.PAUSED, EnumSet.of(JobStatus.OPEN, JobStatus.CLOSED),
            JobStatus.CLOSED, EnumSet.noneOf(JobStatus.class),
            JobStatus.DELETED, EnumSet.noneOf(JobStatus.class)
    );

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final String DEFAULT_SORT_BY = "postedAt";
    private static final String DEFAULT_SORT_DIRECTION = "DESC";

    @Override
    @Transactional
    public JobResponse createJob(UUID recruiterId, JobRequest request) {
        validateSalaryRange(request.getSalaryMin(), request.getSalaryMax());

        // ── Subscription limit enforcement ──
        enforceSubscriptionLimits(recruiterId);

        Job savedJob = repository.save(jobMapper.toEntity(request, recruiterId));
        jobSearchIndexer.sync(savedJob);
        notificationProducer.sendJobCreated(savedJob.getJobId());
        return jobMapper.toResponse(savedJob);
    }

    @Override
    public PagedJobResponse findJobs(JobSearchRequest request, AuthenticatedUser currentUser) {
        validateSalaryRange(request.getSalaryMin(), request.getSalaryMax());
        JobSearchRequest securedRequest = secureSearchRequest(request, currentUser);

        Pageable pageable = buildPageable(request);

        Page<Job> page = repository.findAll(
                JobSpecifications.withFilters(securedRequest),
                pageable
        );

        List<JobResponse> content = page.getContent().stream()
                .map(jobMapper::toResponse)
                .toList();

        return PagedJobResponse.builder()
                .content(content)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional
    public JobResponse getJobById(Long jobId, AuthenticatedUser currentUser) {
        Job job = findJobById(jobId);

        if (job.getStatus() == JobStatus.DELETED) {
            throw new JobNotFoundException("Job not found with id: " + jobId);
        }
        if (job.getStatus() != JobStatus.OPEN && !isOwnerOrAdmin(currentUser, job)) {
            throw new AccessDeniedException("Only the owning recruiter can view this job");
        }

        // Increment view count for public views
        job.setViewCount(job.getViewCount() == null ? 1L : job.getViewCount() + 1);
        repository.save(job);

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
    public void deleteJob(Long jobId, AuthenticatedUser currentUser) {
        Job job = findJobById(jobId);
        assertOwnership(job, currentUser);

        job.setStatus(JobStatus.DELETED);
        repository.save(job);
        jobSearchIndexer.delete(jobId);
        notificationProducer.sendJobStatusChanged(jobId, JobStatus.DELETED.name());
    }

    @Override
    @Transactional
    public JobResponse changeStatus(Long jobId, AuthenticatedUser currentUser, JobStatus status) {
        if (status == JobStatus.DELETED) {
            throw new IllegalArgumentException("Use DELETE /api/v1/jobs/{jobId} to delete a job");
        }

        Job job = findJobById(jobId);
        assertOwnership(job, currentUser);

        validateStatusTransition(job.getStatus(), status);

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

    @Override
    public List<JobResponse> getAllJobsByRecruiter(UUID recruiterId) {
        return repository.findByPostedByAndStatusNot(recruiterId, JobStatus.DELETED)
                .stream()
                .map(jobMapper::toResponse)
                .toList();
    }

    @Override
    public List<JobResponse> getAllNonDeletedJobs() {
        return repository.findByStatusNot(JobStatus.DELETED)
                .stream()
                .map(jobMapper::toResponse)
                .toList();
    }

    // ── Private helpers ──────────────────────────────────────────

    private Job findJobById(Long jobId) {
        return repository.findById(jobId)
                .orElseThrow(() -> new JobNotFoundException("Job not found with id: " + jobId));
    }

    private void validateSalaryRange(Double salaryMin, Double salaryMax) {
        if (salaryMin != null && salaryMax != null && salaryMin > salaryMax) {
            throw new IllegalArgumentException("salaryMax must be greater than or equal to salaryMin");
        }
    }

    private void validateStatusTransition(JobStatus current, JobStatus target) {
        Set<JobStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, EnumSet.noneOf(JobStatus.class));
        if (!allowed.contains(target)) {
            throw new IllegalStatusTransitionException(
                    "Cannot transition job status from " + current + " to " + target
                            + ". Allowed transitions from " + current + ": " + allowed);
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

    private void assertOwnership(Job job, AuthenticatedUser currentUser) {
        if (job.getStatus() == JobStatus.DELETED) {
            throw new JobNotFoundException("Job not found with id: " + job.getJobId());
        }
        if ("ADMIN".equalsIgnoreCase(currentUser.role())) {
            return; // Admin can modify any job
        }
        if (!job.getPostedBy().equals(currentUser.userId())) {
            throw new AccessDeniedException("You can modify only your own jobs");
        }
    }

    private boolean isOwner(AuthenticatedUser currentUser, Job job) {
        return currentUser != null
                && "RECRUITER".equalsIgnoreCase(currentUser.role())
                && currentUser.userId().equals(job.getPostedBy());
    }

    private boolean isOwnerOrAdmin(AuthenticatedUser currentUser, Job job) {
        if (currentUser == null) return false;
        if ("ADMIN".equalsIgnoreCase(currentUser.role())) return true;
        return isOwner(currentUser, job);
    }

    private JobSearchRequest secureSearchRequest(JobSearchRequest request, AuthenticatedUser currentUser) {
        JobSearchRequest securedRequest = new JobSearchRequest();
        securedRequest.setTitle(request.getTitle());
        securedRequest.setCategory(request.getCategory());
        securedRequest.setLocation(request.getLocation());
        securedRequest.setType(request.getType());
        securedRequest.setSkill(request.getSkill());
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
            if (currentUser == null || (!"RECRUITER".equalsIgnoreCase(currentUser.role()) && !"ADMIN".equalsIgnoreCase(currentUser.role()))) {
                throw new AccessDeniedException("Only recruiters and admins can filter non-open jobs");
            }

            if ("RECRUITER".equalsIgnoreCase(currentUser.role())) {
                if (securedRequest.getPostedBy() == null) {
                    securedRequest.setPostedBy(currentUser.userId());
                } else if (!currentUser.userId().equals(securedRequest.getPostedBy())) {
                    throw new AccessDeniedException("You can query non-open jobs only for your own recruiter account");
                }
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

    private Pageable buildPageable(JobSearchRequest request) {
        int page = request.getPage() != null ? request.getPage() : DEFAULT_PAGE;
        int size = request.getSize() != null ? request.getSize() : DEFAULT_SIZE;
        String sortBy = request.getSortBy() != null && !request.getSortBy().isBlank()
                ? request.getSortBy() : DEFAULT_SORT_BY;
        Sort.Direction direction = "ASC".equalsIgnoreCase(request.getSortDirection())
                ? Sort.Direction.ASC : Sort.Direction.DESC;

        return PageRequest.of(page, size, Sort.by(direction, sortBy));
    }

    /**
     * Calls Subscription-Service to check whether the recruiter's current plan allows
     * posting a new job. For ENTERPRISE / unlimitedJobPosting=true plans, posting is
     * always allowed. For FREE / PROFESSIONAL plans, the canPostJob flag from
     * subscription-service is used to enforce the limit.
     */
    private void enforceSubscriptionLimits(UUID recruiterId) {
        SubscriptionLimitResponse limits = subscriptionServiceClient.getSubscriptionLimits(recruiterId);

        // Enterprise / unlimited plans bypass the check
        if (limits.isUnlimitedJobPosting()) {
            log.debug("Recruiter {} has unlimited job posting (plan={}). Allowing job creation.",
                    recruiterId, limits.getPlan());
            return;
        }

        // For limited plans, respect the canPostJob flag computed by subscription-service
        if (!limits.isCanPostJob()) {
            log.info("Recruiter {} has reached job posting limit (plan={}, limit={}). Blocking job creation.",
                    recruiterId, limits.getPlan(), limits.getJobPostingLimit());
            throw new SubscriptionLimitExceededException(
                    "Your subscription plan limit has been reached. Please upgrade your plan.");
        }

        log.debug("Recruiter {} subscription check passed (plan={}, limit={}).",
                recruiterId, limits.getPlan(), limits.getJobPostingLimit());
    }
}

