package com.hireconnect.application.service;

import com.hireconnect.application.config.AuthenticatedUser;
import com.hireconnect.application.dto.ApplicationRequest;
import com.hireconnect.application.dto.ApplicationResponse;
import com.hireconnect.application.enums.ApplicationStatus;

import java.util.List;
import java.util.UUID;

public interface ApplicationService {

    ApplicationResponse submitApplication(AuthenticatedUser currentUser, ApplicationRequest request);

    List<ApplicationResponse> getAllApplications();

    ApplicationResponse getApplicationById(UUID applicationId, AuthenticatedUser currentUser);

    List<ApplicationResponse> getOwnApplications(AuthenticatedUser currentUser);

    List<ApplicationResponse> getApplicationsByCandidate(UUID candidateId, AuthenticatedUser currentUser);

    List<ApplicationResponse> getApplicationsByJob(Long jobId, AuthenticatedUser currentUser);

    List<ApplicationResponse> getApplicationsByJobAndStatus(Long jobId, ApplicationStatus status, AuthenticatedUser currentUser);

    List<ApplicationResponse> getOwnRecruiterApplications(AuthenticatedUser currentUser);

    List<ApplicationResponse> getOwnRecruiterApplicationsByStatus(ApplicationStatus status, AuthenticatedUser currentUser);

    List<ApplicationResponse> getApplicationsByStatus(ApplicationStatus status);

    long countByJobId(Long jobId);

    ApplicationResponse updateStatus(UUID applicationId, ApplicationStatus status, AuthenticatedUser currentUser);

    ApplicationResponse withdrawApplication(UUID applicationId, AuthenticatedUser currentUser);
}
