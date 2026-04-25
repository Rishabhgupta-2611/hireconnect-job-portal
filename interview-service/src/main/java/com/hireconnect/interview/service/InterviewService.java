package com.hireconnect.interview.service;

import com.hireconnect.interview.config.AuthenticatedUser;
import com.hireconnect.interview.dto.FeedbackUpdateRequest;
import com.hireconnect.interview.dto.InterviewRequest;
import com.hireconnect.interview.dto.InterviewResponse;
import com.hireconnect.interview.dto.RescheduleRequest;
import com.hireconnect.interview.enums.InterviewStatus;

import java.util.List;
import java.util.UUID;

public interface InterviewService {

    InterviewResponse scheduleInterview(AuthenticatedUser currentUser, InterviewRequest request);

    List<InterviewResponse> getAllInterviews();

    InterviewResponse getInterviewById(UUID interviewId, AuthenticatedUser currentUser);

    List<InterviewResponse> getOwnCandidateInterviews(AuthenticatedUser currentUser);

    List<InterviewResponse> getCandidateInterviews(UUID candidateId, AuthenticatedUser currentUser);

    List<InterviewResponse> getOwnRecruiterInterviews(AuthenticatedUser currentUser);

    List<InterviewResponse> getRecruiterInterviews(UUID recruiterId, AuthenticatedUser currentUser);

    InterviewResponse confirmInterview(UUID interviewId, AuthenticatedUser currentUser);

    InterviewResponse rescheduleInterview(UUID interviewId, RescheduleRequest request, AuthenticatedUser currentUser);

    InterviewResponse cancelInterview(UUID interviewId, AuthenticatedUser currentUser);

    InterviewResponse updateStatus(UUID interviewId, InterviewStatus status, AuthenticatedUser currentUser);

    InterviewResponse updateFeedback(UUID interviewId, FeedbackUpdateRequest request, AuthenticatedUser currentUser);
}
