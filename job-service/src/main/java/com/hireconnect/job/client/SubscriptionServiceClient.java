package com.hireconnect.job.client;

import com.hireconnect.job.dto.SubscriptionLimitResponse;
import com.hireconnect.job.exception.DownstreamServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.util.UUID;

/**
 * REST client for calling the Subscription-Service limits endpoint.
 * Used to enforce subscription-based job posting limits before job creation.
 */
@Slf4j
@Component
public class SubscriptionServiceClient {

    private final RestTemplate restTemplate;

    @Value("${subscription-service.url}")
    private String subscriptionServiceUrl;

    public SubscriptionServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Fetches the subscription limits for a given recruiter.
     *
     * @param recruiterId the UUID of the recruiter
     * @return SubscriptionLimitResponse containing plan, limits, and canPostJob flag
     * @throws DownstreamServiceException if subscription-service is unavailable or returns an error
     */
    public SubscriptionLimitResponse getSubscriptionLimits(UUID recruiterId) {
        String url = subscriptionServiceUrl + "/api/v1/subscriptions/recruiter/" + recruiterId + "/limits";

        try {
            ResponseEntity<SubscriptionLimitResponse> response =
                    restTemplate.getForEntity(url, SubscriptionLimitResponse.class);

            SubscriptionLimitResponse body = response.getBody();
            if (body == null) {
                log.warn("Subscription service returned empty body for recruiter {}", recruiterId);
                throw new DownstreamServiceException(
                        "Subscription service returned an empty response. Please try again later.");
            }

            log.debug("Subscription limits for recruiter {}: plan={}, canPostJob={}, unlimited={}",
                    recruiterId, body.getPlan(), body.isCanPostJob(), body.isUnlimitedJobPosting());

            return body;

        } catch (HttpClientErrorException.NotFound ex) {
            log.info("No subscription found for recruiter {}. Defaulting to FREE plan limits.", recruiterId);
            return SubscriptionLimitResponse.builder()
                    .plan("FREE")
                    .status("ACTIVE")
                    .jobPostingLimit(3)
                    .unlimitedJobPosting(false)
                    .canPostJob(true)
                    .build();

        } catch (RestClientResponseException ex) {
            log.warn("Subscription service returned status {} for recruiter {}: {}",
                    ex.getStatusCode(), recruiterId, ex.getMessage());
            throw new DownstreamServiceException(
                    "Subscription service request failed. Please try again later.");

        } catch (RestClientException ex) {
            log.warn("Subscription service unavailable for recruiter {}: {}", recruiterId, ex.getMessage());
            throw new DownstreamServiceException(
                    "Subscription service is currently unavailable. Please try again later.");
        }
    }
}
