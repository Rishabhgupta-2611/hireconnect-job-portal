package com.hireconnect.web.service;

import com.hireconnect.web.dto.ApplicationDto;
import com.hireconnect.web.dto.ApplicationRequestDto;
import com.hireconnect.web.enums.ApplicationStatus;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ApplicationService {

    ApplicationDto applyForJob(ApplicationRequestDto request);

    List<ApplicationDto> getCurrentCandidateApplications();

    List<ApplicationDto> getApplicationsByJob(Long jobId);

    List<ApplicationDto> getApplicationsByJobIds(Collection<Long> jobIds);

    List<ApplicationDto> getAllApplications();

    ApplicationDto getApplicationById(UUID applicationId);

    ApplicationDto updateStatus(UUID applicationId, ApplicationStatus status);
}
