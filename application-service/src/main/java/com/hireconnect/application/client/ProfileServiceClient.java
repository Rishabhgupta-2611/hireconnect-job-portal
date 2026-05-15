package com.hireconnect.application.client;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;
import java.util.UUID;

/**
 * Client to fetch candidate profile information from profile-service.
 * Used to auto-fill resume URL during job application submission.
 */
@Slf4j
@Component
public class ProfileServiceClient {

    private final RestTemplate restTemplate;

    @Value("${profile-service.url:http://profile-service:8082}")
    private String profileServiceUrl;

    public ProfileServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Fetch the resume URL from a candidate's profile.
     * Returns null if profile not found or no resume uploaded.
     */
    public String getCandidateResumeUrl(UUID candidateId) {
        try {
            String url = profileServiceUrl + "/api/v1/profiles/candidates/" + candidateId;
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    authEntity(),
                    new ParameterizedTypeReference<>() {}
            );
            Map<String, Object> body = response.getBody();
            if (body != null && body.containsKey("resumeUrl")) {
                Object resumeUrl = body.get("resumeUrl");
                if (resumeUrl != null && !resumeUrl.toString().isBlank()) {
                    return resumeUrl.toString();
                }
            }
        } catch (Exception e) {
            log.debug("Could not fetch candidate profile for resume URL (userId={}): {}", candidateId, e.getMessage());
        }
        return null;
    }

    /**
     * Forward the caller's Authorization header.
     */
    private HttpEntity<Void> authEntity() {
        HttpHeaders headers = new HttpHeaders();
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
                if (authHeader != null && !authHeader.isBlank()) {
                    headers.set(HttpHeaders.AUTHORIZATION, authHeader);
                }
            }
        } catch (Exception e) {
            log.debug("Could not extract Authorization header: {}", e.getMessage());
        }
        return new HttpEntity<>(headers);
    }
}
