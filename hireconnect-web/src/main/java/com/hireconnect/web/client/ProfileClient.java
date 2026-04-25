package com.hireconnect.web.client;

import com.hireconnect.web.dto.BookmarkJobDto;
import com.hireconnect.web.dto.CandidateProfileRequestDto;
import com.hireconnect.web.dto.ProfileDto;
import com.hireconnect.web.dto.ProfileEnvelopeDto;
import com.hireconnect.web.dto.RecruiterProfileRequestDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.UUID;

@FeignClient(
        name = "profile-service",
        path = "/api/v1/profiles",
        configuration = com.hireconnect.web.config.FeignConfig.class
)
public interface ProfileClient {

    @PostMapping("/candidates")
    ProfileDto createCandidateProfile(@RequestBody CandidateProfileRequestDto request);

    @PostMapping("/recruiters")
    ProfileDto createRecruiterProfile(@RequestBody RecruiterProfileRequestDto request);

    @GetMapping("/me")
    ProfileEnvelopeDto getMyProfile();

    @GetMapping("/candidates/{userId}")
    ProfileDto getCandidateProfile(@PathVariable("userId") UUID userId);

    @GetMapping("/recruiters/{userId}")
    ProfileDto getRecruiterProfile(@PathVariable("userId") UUID userId);

    @GetMapping("/saved-jobs")
    List<BookmarkJobDto> getSavedJobs();

    @PostMapping("/saved-jobs/{jobId}")
    void saveJob(@PathVariable("jobId") Long jobId);

    @DeleteMapping("/saved-jobs/{jobId}")
    void unsaveJob(@PathVariable("jobId") Long jobId);

    @GetMapping("/candidates")
    List<ProfileDto> getAllCandidateProfiles();

    @GetMapping("/recruiters")
    List<ProfileDto> getAllRecruiterProfiles();
}
