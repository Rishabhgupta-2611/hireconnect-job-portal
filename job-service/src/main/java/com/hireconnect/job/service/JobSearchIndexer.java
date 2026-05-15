package com.hireconnect.job.service;

import com.hireconnect.job.document.JobDocument;
import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.repository.JobSearchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Resilient Elasticsearch indexer for {@link Job} entities.
 *
 * <p>Design contract:
 * <ul>
 *   <li>Never throws — every public method swallows ES exceptions and logs a warning.</li>
 *   <li>Lazily creates the "jobs" index (+ mapping) on first write if it doesn't exist.</li>
 *   <li>If ES is unreachable, the app keeps running; search falls back to PostgreSQL.</li>
 * </ul>
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class JobSearchIndexer {

    private final JobSearchRepository jobSearchRepository;
    private final ElasticsearchOperations elasticsearchOperations;

    /** Tracks whether we've already ensured the index exists in the current JVM lifetime. */
    private final AtomicBoolean indexVerified = new AtomicBoolean(false);

    /**
     * Returns {@code true} if Elasticsearch is reachable and the index is usable.
     */
    public boolean isAvailable() {
        try {
            ensureIndex();
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    public void sync(Job job) {
        try {
            ensureIndex();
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
            ensureIndex();
            jobSearchRepository.deleteById(jobId);
        } catch (Exception ex) {
            log.warn("Skipping Elasticsearch delete for job {}: {}", jobId, ex.getMessage());
        }
    }

    public void rebuild(Iterable<Job> jobs) {
        try {
            ensureIndex();
        } catch (Exception ex) {
            log.warn("Elasticsearch unavailable — skipping full rebuild: {}", ex.getMessage());
            return;
        }
        for (Job job : jobs) {
            sync(job);
        }
    }

    /**
     * Lazily creates the index and mapping if they don't already exist.
     * This replaces the auto-create-on-startup behaviour that was causing timeouts.
     */
    private void ensureIndex() {
        if (indexVerified.get()) {
            return;
        }
        try {
            IndexOperations indexOps = elasticsearchOperations.indexOps(IndexCoordinates.of("jobs"));
            if (!indexOps.exists()) {
                indexOps.create();
                indexOps.putMapping(indexOps.createMapping(JobDocument.class));
                log.info("Created Elasticsearch index [jobs] with mapping");
            }
            indexVerified.set(true);
        } catch (Exception ex) {
            log.warn("Could not verify/create Elasticsearch index [jobs]: {}", ex.getMessage());
            throw ex; // let caller's catch block handle the fallback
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
                .postedBy(job.getPostedBy() != null ? job.getPostedBy().toString() : null)
                .build();
    }
}
