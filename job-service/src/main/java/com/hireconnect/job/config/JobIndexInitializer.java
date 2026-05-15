package com.hireconnect.job.config;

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

/**
 * Optional startup runner that re-indexes all OPEN jobs into Elasticsearch.
 *
 * <p>Activation: set {@code app.search.reindex-on-startup=true} in YAML or env.
 *
 * <p>The entire run is wrapped in a try-catch so that a failed re-index
 * <b>never</b> prevents the application from starting.
 */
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
            if (!jobSearchIndexer.isAvailable()) {
                log.warn("Elasticsearch is not available — skipping startup reindex");
                return;
            }

            java.util.List<Job> jobs = jobRepository.findByStatus(JobStatus.OPEN);
            jobSearchIndexer.rebuild(jobs);

            log.info("Successfully indexed {} jobs in Elasticsearch", jobs.size());
        } catch (Exception e) {
            log.error("Failed to initialize job index (app will continue): {}", e.getMessage());
        }
    }
}
