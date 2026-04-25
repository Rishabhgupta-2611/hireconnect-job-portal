package com.hireconnect.web.service;

import com.hireconnect.web.dto.InterviewDto;

import java.util.List;
import java.util.UUID;

public interface InterviewService {

    InterviewDto scheduleInterview(InterviewDto interviewDto);

    List<InterviewDto> getCurrentCandidateInterviews();

    List<InterviewDto> getCurrentRecruiterInterviews();

    InterviewDto getInterviewById(UUID interviewId);
}
