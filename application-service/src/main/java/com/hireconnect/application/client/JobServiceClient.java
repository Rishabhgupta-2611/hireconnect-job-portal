package com.hireconnect.application.client;

import com.hireconnect.application.exception.DownstreamServiceException;
import com.hireconnect.application.exception.RelatedResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class JobServiceClient {

    private final RestTemplate restTemplate;

    @Value("${job-service.url}")
    private String jobServiceUrl;

    public JobServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public UUID getRecruiterIdByJobId(Long jobId) {
        try {
            String url = jobServiceUrl + "/api/v1/jobs/" + jobId;
            @SuppressWarnings("rawtypes")
            ResponseEntity<Map> response = restTemplate.getForEntity(url, Map.class);
            Map<?, ?> body = response.getBody();

            if (body == null || body.get("postedBy") == null) {
                throw new RelatedResourceNotFoundException("Job not found with id: " + jobId);
            }

            Object postedBy = body.get("postedBy");
            return UUID.fromString(postedBy.toString());
        } catch (HttpClientErrorException.NotFound ex) {
            throw new RelatedResourceNotFoundException("Job not found with id: " + jobId);
        } catch (RestClientResponseException ex) {
            log.warn("Job service returned status {} for job {}: {}", ex.getStatusCode(), jobId, ex.getMessage());
            throw new DownstreamServiceException("Job service request failed");
        } catch (RestClientException ex) {
            log.warn("Job service unavailable for job {}: {}", jobId, ex.getMessage());
            throw new DownstreamServiceException("Job service is unavailable");
        } catch (IllegalArgumentException ex) {
            throw new DownstreamServiceException("Job service returned an invalid recruiter identifier");
        }
    }
}
