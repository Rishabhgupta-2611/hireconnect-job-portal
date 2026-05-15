package com.hireconnect.job.repository;

import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.enums.JobType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.cloud.compatibility-verifier.enabled=false"
})
class JobRepositoryTest {

    @Autowired
    private JobRepository jobRepository;

    @Test
    void repositoryQueriesFilterJobsByCommonSearchFields() {
        UUID recruiterId = UUID.randomUUID();
        Job openJavaJob = jobRepository.save(job(recruiterId, "Senior Java Developer", "TECHNOLOGY", "Bangalore", JobStatus.OPEN));
        Job closedDesignJob = jobRepository.save(job(recruiterId, "Product Designer", "DESIGN", "Mumbai", JobStatus.CLOSED));

        assertThat(jobRepository.findByTitleContainingIgnoreCase("java")).containsExactly(openJavaJob);
        assertThat(jobRepository.findByCategoryIgnoreCase("technology")).containsExactly(openJavaJob);
        assertThat(jobRepository.findByLocationIgnoreCase("mumbai")).containsExactly(closedDesignJob);
        assertThat(jobRepository.findByPostedBy(recruiterId)).containsExactlyInAnyOrder(openJavaJob, closedDesignJob);
        assertThat(jobRepository.findByPostedByAndStatus(recruiterId, JobStatus.OPEN)).containsExactly(openJavaJob);
        assertThat(jobRepository.findByStatus(JobStatus.CLOSED)).containsExactly(closedDesignJob);
    }

    @Test
    void repositoryCountsAndExcludesDeletedJobs() {
        UUID recruiterId = UUID.randomUUID();
        Job openJob = jobRepository.save(job(recruiterId, "Backend Engineer", "TECHNOLOGY", "Pune", JobStatus.OPEN));
        Job deletedJob = jobRepository.save(job(recruiterId, "Legacy Support", "TECHNOLOGY", "Pune", JobStatus.DELETED));

        assertThat(jobRepository.countByPostedBy(recruiterId)).isEqualTo(2L);
        assertThat(jobRepository.countByCategoryIgnoreCase("technology")).isEqualTo(2L);
        assertThat(jobRepository.countByPostedByAndStatus(recruiterId, JobStatus.OPEN)).isEqualTo(1L);
        assertThat(jobRepository.countByPostedByAndStatusNot(recruiterId, JobStatus.DELETED)).isEqualTo(1L);
        assertThat(jobRepository.findByStatusNot(JobStatus.DELETED)).containsExactly(openJob);
        assertThat(jobRepository.findByPostedByAndStatusNot(recruiterId, JobStatus.DELETED)).containsExactly(openJob);
        assertThat(jobRepository.findByStatus(JobStatus.DELETED)).containsExactly(deletedJob);
    }

    private Job job(UUID recruiterId, String title, String category, String location, JobStatus status) {
        return Job.builder()
                .title(title)
                .category(category)
                .type(JobType.FULL_TIME)
                .location(location)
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
}
