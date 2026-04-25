package com.hireconnect.web.client;

import com.hireconnect.web.dto.InterviewDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.UUID;

@FeignClient(
        name = "interview-service",
        path = "/api/v1/interviews",
        configuration = com.hireconnect.web.config.FeignConfig.class
)
public interface InterviewClient {

    @PostMapping
    InterviewDto scheduleInterview(@RequestBody InterviewDto request);

    @GetMapping("/candidate/me")
    List<InterviewDto> getMyCandidateInterviews();

    @GetMapping("/recruiter/me")
    List<InterviewDto> getMyRecruiterInterviews();

    @GetMapping("/{interviewId}")
    InterviewDto getInterviewById(@PathVariable("interviewId") UUID interviewId);
}
