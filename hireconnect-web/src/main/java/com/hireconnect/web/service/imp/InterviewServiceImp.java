package com.hireconnect.web.service.imp;

import com.hireconnect.web.client.InterviewClient;
import com.hireconnect.web.dto.InterviewDto;
import com.hireconnect.web.exception.BadRequestException;
import com.hireconnect.web.exception.ResourceNotFoundException;
import com.hireconnect.web.exception.ServiceUnavailableException;
import com.hireconnect.web.service.InterviewService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InterviewServiceImp implements InterviewService {

    private final InterviewClient interviewClient;

    @Override
    public InterviewDto scheduleInterview(InterviewDto interviewDto) {
        try {
            return interviewClient.scheduleInterview(interviewDto);
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("The interview details were invalid.");
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("The selected application could not be found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to schedule the interview right now.");
        }
    }

    @Override
    public List<InterviewDto> getCurrentCandidateInterviews() {
        try {
            return interviewClient.getMyCandidateInterviews();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load your interviews right now.");
        }
    }

    @Override
    public List<InterviewDto> getCurrentRecruiterInterviews() {
        try {
            return interviewClient.getMyRecruiterInterviews();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load recruiter interviews right now.");
        }
    }

    @Override
    public InterviewDto getInterviewById(UUID interviewId) {
        try {
            return interviewClient.getInterviewById(interviewId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Interview not found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load the interview details.");
        }
    }
}
