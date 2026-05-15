package com.hireconnect.job.service;

import com.hireconnect.job.client.SubscriptionServiceClient;
import com.hireconnect.job.config.AuthenticatedUser;
import com.hireconnect.job.dto.JobRequest;
import com.hireconnect.job.dto.JobResponse;
import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.enums.JobType;
import com.hireconnect.job.exception.IllegalStatusTransitionException;
import com.hireconnect.job.messaging.JobNotificationProducer;
import com.hireconnect.job.repository.JobRepository;
import com.hireconnect.job.util.JobMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobServiceImplTest {

    @Mock
    private JobRepository repository;

    @Mock
    private JobNotificationProducer notificationProducer;

    @Mock
    private JobMapper jobMapper;

    @Mock
    private JobSearchIndexer jobSearchIndexer;

    @Mock
    private SubscriptionServiceClient subscriptionServiceClient;

    @InjectMocks
    private JobServiceImpl jobService;

    @Test
    void getJobByIdIncrementsViewCountForOpenJobs() {
        UUID recruiterId = UUID.randomUUID();
        Job job = job(recruiterId, JobStatus.OPEN);
        job.setViewCount(3L);
        JobResponse response = JobResponse.builder()
                .jobId(job.getJobId())
                .title(job.getTitle())
                .viewCount(4L)
                .status(JobStatus.OPEN)
                .build();

        when(repository.findById(job.getJobId())).thenReturn(Optional.of(job));
        when(repository.save(job)).thenReturn(job);
        when(jobMapper.toResponse(job)).thenReturn(response);

        JobResponse result = jobService.getJobById(job.getJobId(), null);

        assertEquals(4L, job.getViewCount());
        assertEquals(response, result);
        verify(repository).save(job);
    }

    @Test
    void getJobByIdRejectsClosedJobForOtherRecruiter() {
        UUID ownerId = UUID.randomUUID();
        UUID otherRecruiterId = UUID.randomUUID();
        Job job = job(ownerId, JobStatus.CLOSED);
        AuthenticatedUser recruiter = new AuthenticatedUser(otherRecruiterId, "other@hireconnect.com", "RECRUITER");

        when(repository.findById(job.getJobId())).thenReturn(Optional.of(job));

        assertThrows(AccessDeniedException.class, () -> jobService.getJobById(job.getJobId(), recruiter));
        verify(repository, never()).save(any(Job.class));
    }

    @Test
    void deleteJobMarksJobDeletedAndPublishesStatusChange() {
        UUID recruiterId = UUID.randomUUID();
        Job job = job(recruiterId, JobStatus.OPEN);
        AuthenticatedUser recruiter = new AuthenticatedUser(recruiterId, "recruiter@hireconnect.com", "RECRUITER");

        when(repository.findById(job.getJobId())).thenReturn(Optional.of(job));

        jobService.deleteJob(job.getJobId(), recruiter);

        assertEquals(JobStatus.DELETED, job.getStatus());
        verify(repository).save(job);
        verify(jobSearchIndexer).delete(job.getJobId());
        verify(notificationProducer).sendJobStatusChanged(job.getJobId(), JobStatus.DELETED.name());
    }

    @Test
    void changeStatusAllowsAdminToModifyAnotherRecruitersJob() {
        UUID recruiterId = UUID.randomUUID();
        Job job = job(recruiterId, JobStatus.PAUSED);
        AuthenticatedUser admin = new AuthenticatedUser(UUID.randomUUID(), "admin@hireconnect.com", "ADMIN");
        JobResponse response = JobResponse.builder()
                .jobId(job.getJobId())
                .status(JobStatus.OPEN)
                .build();

        when(repository.findById(job.getJobId())).thenReturn(Optional.of(job));
        when(repository.save(job)).thenReturn(job);
        when(jobMapper.toResponse(job)).thenReturn(response);

        JobResponse result = jobService.changeStatus(job.getJobId(), admin, JobStatus.OPEN);

        assertEquals(JobStatus.OPEN, job.getStatus());
        assertEquals(response, result);
        verify(jobSearchIndexer).sync(job);
        verify(notificationProducer).sendJobStatusChanged(job.getJobId(), JobStatus.OPEN.name());
    }

    @Test
    void changeStatusRejectsIllegalTransition() {
        UUID recruiterId = UUID.randomUUID();
        Job job = job(recruiterId, JobStatus.CLOSED);
        AuthenticatedUser recruiter = new AuthenticatedUser(recruiterId, "recruiter@hireconnect.com", "RECRUITER");

        when(repository.findById(job.getJobId())).thenReturn(Optional.of(job));

        assertThrows(IllegalStatusTransitionException.class,
                () -> jobService.changeStatus(job.getJobId(), recruiter, JobStatus.OPEN));

        verify(repository, never()).save(any(Job.class));
    }

    @Test
    void getTopCategoriesCountsOnlyNonDeletedJobs() {
        UUID recruiterId = UUID.randomUUID();
        when(repository.findAll()).thenReturn(List.of(
                job(recruiterId, JobStatus.OPEN),
                job(recruiterId, JobStatus.OPEN),
                job(recruiterId, "UI Designer", "DESIGN", JobStatus.PAUSED),
                job(recruiterId, "Legacy Job", "TECHNOLOGY", JobStatus.DELETED)
        ));

        var result = jobService.getTopCategories();

        assertEquals(2L, result.get("TECHNOLOGY"));
        assertEquals(1L, result.get("DESIGN"));
    }

    @Test
    void getJobViewCountAllowsOwnerOnClosedJob() {
        UUID recruiterId = UUID.randomUUID();
        Job job = job(recruiterId, JobStatus.CLOSED);
        job.setViewCount(17L);
        AuthenticatedUser recruiter = new AuthenticatedUser(recruiterId, "recruiter@hireconnect.com", "RECRUITER");

        when(repository.findById(job.getJobId())).thenReturn(Optional.of(job));

        Long result = jobService.getJobViewCount(job.getJobId(), recruiter);

        assertEquals(17L, result);
    }

    @Test
    void updateJobRejectsInvalidSalaryRange() {
        JobRequest request = validRequest();
        request.setSalaryMin(2_000_000.0);
        request.setSalaryMax(1_000_000.0);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> jobService.updateJob(10L, UUID.randomUUID(), request)
        );

        assertEquals("salaryMax must be greater than or equal to salaryMin", exception.getMessage());
    }

    private Job job(UUID recruiterId, JobStatus status) {
        return job(recruiterId, "Senior Java Developer", "TECHNOLOGY", status);
    }

    private Job job(UUID recruiterId, String title, String category, JobStatus status) {
        return Job.builder()
                .jobId(101L + Math.abs(title.hashCode()))
                .title(title)
                .category(category)
                .type(JobType.FULL_TIME)
                .location("Bangalore")
                .minSalary(1_200_000.0)
                .maxSalary(2_400_000.0)
                .description("Build and maintain scalable Spring Boot microservices for HireConnect.")
                .skills(List.of("Java", "Spring Boot"))
                .experienceRequired(4)
                .postedBy(recruiterId)
                .status(status)
                .postedAt(LocalDateTime.now())
                .company("HireConnect")
                .viewCount(0L)
                .build();
    }

    private JobRequest validRequest() {
        JobRequest request = new JobRequest();
        request.setTitle("Senior Java Developer");
        request.setCategory("TECHNOLOGY");
        request.setType(JobType.FULL_TIME);
        request.setLocation("Bangalore");
        request.setSalaryMin(1_200_000.0);
        request.setSalaryMax(2_400_000.0);
        request.setSkills(List.of("Java", "Spring Boot"));
        request.setExperienceRequired(4);
        request.setDescription("Build and maintain scalable Spring Boot microservices for HireConnect.");
        request.setCompany("HireConnect");
        return request;
    }
}
