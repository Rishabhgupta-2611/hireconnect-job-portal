package com.hireconnect.notification.client;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight client to resolve user display names from profile-service.
 * Uses configurable base URL via RestTemplate.
 * Forwards the caller's JWT so profile-service authorises the request.
 * Includes a simple in-memory cache to avoid redundant calls within a request cycle.
 */
@Component
public class ProfileServiceClient {

    private static final Logger log = LoggerFactory.getLogger(ProfileServiceClient.class);

    private final RestTemplate restTemplate;

    @Value("${profile-service.url:http://profile-service:8082}")
    private String profileServiceUrl;

    // Simple per-instance cache – acceptable because this bean is a singleton
    // and the cache avoids repeated calls for the same userId within a short window.
    private final ConcurrentHashMap<UUID, ProfileInfo> profileCache = new ConcurrentHashMap<>();

    public ProfileServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Structured profile information resolved from profile-service.
     */
    public record ProfileInfo(String displayName, String role, String companyName) {}

    /**
     * Resolve a display name for the given userId.
     * Tries candidate profile first, then recruiter profile.
     * Returns null if the name could not be resolved (caller should use a fallback).
     */
    public String resolveDisplayName(UUID userId) {
        if (userId == null) {
            return null;
        }
        ProfileInfo info = resolveProfileInfo(userId);
        return info != null ? info.displayName() : null;
    }

    /**
     * Resolve full profile info (name, role, companyName) for the given userId.
     * Tries candidate profile first, then recruiter profile.
     * Returns null if profile could not be resolved.
     */
    public ProfileInfo resolveProfileInfo(UUID userId) {
        if (userId == null) {
            return null;
        }

        ProfileInfo cached = profileCache.get(userId);
        if (cached != null) {
            return cached;
        }

        // Try candidate profile
        ProfileInfo info = fetchCandidateInfo(userId);

        // Fall back to recruiter profile
        if (info == null) {
            info = fetchRecruiterInfo(userId);
        }

        if (info != null) {
            profileCache.put(userId, info);
        }

        return info;
    }

    private ProfileInfo fetchCandidateInfo(UUID userId) {
        try {
            String url = profileServiceUrl + "/api/v1/profiles/candidates/" + userId;
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    authEntity(),
                    new ParameterizedTypeReference<>() {}
            );
            Map<String, Object> body = response.getBody();
            if (body != null && body.containsKey("fullName")) {
                Object fullName = body.get("fullName");
                if (fullName != null && !fullName.toString().isBlank()) {
                    return new ProfileInfo(fullName.toString(), "CANDIDATE", null);
                }
            }
        } catch (Exception e) {
            log.debug("Could not fetch candidate profile for userId={}: {}", userId, e.getMessage());
        }
        return null;
    }

    private ProfileInfo fetchRecruiterInfo(UUID userId) {
        try {
            String url = profileServiceUrl + "/api/v1/profiles/recruiters/" + userId;
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    authEntity(),
                    new ParameterizedTypeReference<>() {}
            );
            Map<String, Object> body = response.getBody();
            if (body != null) {
                Object fullName = body.get("fullName");
                Object companyName = body.get("companyName");

                String nameStr = (fullName != null && !fullName.toString().isBlank()) ? fullName.toString() : null;
                String companyStr = (companyName != null && !companyName.toString().isBlank()) ? companyName.toString() : null;

                // Build display name: prefer "Name (Company)", fallback to just name or just company
                String displayName;
                if (nameStr != null && companyStr != null) {
                    displayName = nameStr + " (" + companyStr + ")";
                } else if (nameStr != null) {
                    displayName = nameStr;
                } else if (companyStr != null) {
                    displayName = companyStr;
                } else {
                    return null;
                }

                return new ProfileInfo(displayName, "RECRUITER", companyStr);
            }
        } catch (Exception e) {
            log.debug("Could not fetch recruiter profile for userId={}: {}", userId, e.getMessage());
        }
        return null;
    }

    /**
     * Build an HttpEntity that forwards the caller's Authorization header
     * so profile-service can validate the JWT and allow the request.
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
            log.debug("Could not extract Authorization header from request context: {}", e.getMessage());
        }
        return new HttpEntity<>(headers);
    }
}
