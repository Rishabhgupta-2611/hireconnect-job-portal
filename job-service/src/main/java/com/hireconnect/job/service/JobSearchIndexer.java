package com.hireconnect.job.service;

import com.hireconnect.job.document.JobDocument;
import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.repository.JobSearchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class JobSearchIndexer {

    private final JobSearchRepository jobSearchRepository;

    public void sync(Job job) {
        try {
            if (job.getStatus() == JobStatus.OPEN) {
                jobSearchRepository.save(toDocument(job));
            } else {
                jobSearchRepository.deleteById(job.getJobId());
            }
        } catch (Exception ex) {
            log.warn("Skipping Elasticsearch sync for job {}: {}", job.getJobId(), ex.getMessage());
        }
    }

    public void delete(Long jobId) {
        try {
            jobSearchRepository.deleteById(jobId);
        } catch (Exception ex) {
            log.warn("Skipping Elasticsearch delete for job {}: {}", jobId, ex.getMessage());
        }
    }

    public void rebuild(Iterable<Job> jobs) {
        for (Job job : jobs) {
            sync(job);
        }
    }

    private JobDocument toDocument(Job job) {
        return JobDocument.builder()
                .jobId(job.getJobId())
                .title(job.getTitle())
                .category(job.getCategory())
                .type(job.getType().name())
                .location(job.getLocation())
                .minSalary(job.getMinSalary())
                .maxSalary(job.getMaxSalary())
                .description(job.getDescription())
                .experienceRequired(job.getExperienceRequired())
                .status(job.getStatus().name())
                .postedBy(job.getPostedBy())
                .build();
    }
}
