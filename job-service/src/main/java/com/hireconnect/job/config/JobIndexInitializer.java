package com.hireconnect.job.config;

import com.hireconnect.job.document.JobDocument;
import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.repository.JobRepository;
import com.hireconnect.job.service.JobSearchIndexer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.search", name = "reindex-on-startup", havingValue = "true")
@RequiredArgsConstructor
public class JobIndexInitializer implements ApplicationRunner {

    private final JobRepository jobRepository;
    private final JobSearchIndexer jobSearchIndexer;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Initializing Elasticsearch job index...");
        
        try {
            java.util.List<Job> jobs = jobRepository.findByStatus(JobStatus.OPEN);
            jobSearchIndexer.rebuild(jobs);
            
            log.info("Successfully indexed {} jobs in Elasticsearch", jobs.size());
        } catch (Exception e) {
            log.error("Failed to initialize job index: {}", e.getMessage());
        }
    }
}
