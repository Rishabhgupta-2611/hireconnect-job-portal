package com.hireconnect.profile.service;

import com.hireconnect.profile.dto.CandidateProfileRequest;
import com.hireconnect.profile.dto.CandidateProfileResponse;
import com.hireconnect.profile.dto.ProfileEnvelopeResponse;
import com.hireconnect.profile.dto.RecruiterProfileRequest;
import com.hireconnect.profile.dto.RecruiterProfileResponse;
import com.hireconnect.profile.dto.ResumeUploadResponse;
import com.hireconnect.profile.dto.SavedJobResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface ProfileService {

    CandidateProfileResponse createCandidateProfile(UUID userId, CandidateProfileRequest request);

    RecruiterProfileResponse createRecruiterProfile(UUID userId, RecruiterProfileRequest request);

    ProfileEnvelopeResponse getOwnProfile(UUID userId);

    CandidateProfileResponse getCandidateProfile(UUID userId);

    RecruiterProfileResponse getRecruiterProfile(UUID userId);

    ProfileEnvelopeResponse getProfileByProfileId(UUID profileId);

    ProfileEnvelopeResponse findProfile(String email, String mobile);

    CandidateProfileResponse updateCandidateProfile(UUID userId, CandidateProfileRequest request);

    RecruiterProfileResponse updateRecruiterProfile(UUID userId, RecruiterProfileRequest request);

    void deleteCandidateProfile(UUID userId);

    void deleteRecruiterProfile(UUID userId);

    List<CandidateProfileResponse> getAllCandidateProfiles();

    List<RecruiterProfileResponse> getAllRecruiterProfiles();

    ResumeUploadResponse uploadResume(UUID userId, MultipartFile file);

    List<SavedJobResponse> getSavedJobs(UUID userId);

    void saveJob(UUID userId, Long jobId);

    void unsaveJob(UUID userId, Long jobId);
}
