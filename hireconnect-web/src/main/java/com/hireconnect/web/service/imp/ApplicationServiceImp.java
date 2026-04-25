package com.hireconnect.web.service.imp;

import com.hireconnect.web.client.ApplicationClient;
import com.hireconnect.web.dto.ApplicationDto;
import com.hireconnect.web.dto.ApplicationRequestDto;
import com.hireconnect.web.dto.ApplicationStatusUpdateRequest;
import com.hireconnect.web.enums.ApplicationStatus;
import com.hireconnect.web.exception.BadRequestException;
import com.hireconnect.web.exception.ResourceNotFoundException;
import com.hireconnect.web.exception.ServiceUnavailableException;
import com.hireconnect.web.service.ApplicationService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ApplicationServiceImp implements ApplicationService {

    private final ApplicationClient applicationClient;

    @Override
    public ApplicationDto applyForJob(ApplicationRequestDto request) {
        try {
            return applicationClient.submitApplication(request);
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("The application details were invalid.");
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("The selected job could not be found.");
        } catch (FeignException.Conflict ex) {
            throw new BadRequestException("You have already applied to this job.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to submit the application right now.");
        }
    }

    @Override
    public List<ApplicationDto> getCurrentCandidateApplications() {
        try {
            return applicationClient.getMyApplications();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load your applications right now.");
        }
    }

    @Override
    public List<ApplicationDto> getApplicationsByJob(Long jobId) {
        try {
            return applicationClient.getApplicationsByJob(jobId);
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load applications for the selected job.");
        }
    }

    @Override
    public List<ApplicationDto> getApplicationsByJobIds(Collection<Long> jobIds) {
        return jobIds.stream()
                .distinct()
                .flatMap(jobId -> getApplicationsByJob(jobId).stream())
                .sorted(Comparator.comparing(ApplicationDto::getAppliedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @Override
    public List<ApplicationDto> getAllApplications() {
        try {
            return applicationClient.getAllApplications();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load applications right now.");
        }
    }

    @Override
    public ApplicationDto getApplicationById(UUID applicationId) {
        try {
            return applicationClient.getApplicationById(applicationId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Application not found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load the application details.");
        }
    }

    @Override
    public ApplicationDto updateStatus(UUID applicationId, ApplicationStatus status) {
        try {
            return applicationClient.updateStatus(
                    applicationId,
                    new ApplicationStatusUpdateRequest(status)
            );
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Application not found.");
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("The application status could not be updated.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to update the application right now.");
        }
    }
}
