package com.hireconnect.web.service;

import com.hireconnect.web.dto.ProfileDto;
import com.hireconnect.web.dto.RegisterRequest;
import com.hireconnect.web.dto.BookmarkJobDto;

import java.util.List;
import java.util.UUID;

public interface ProfileService {

    ProfileDto bootstrapCurrentUserProfile(RegisterRequest request);

    ProfileDto getCurrentProfile();

    ProfileDto getCandidateProfile(UUID userId);

    ProfileDto getRecruiterProfile(UUID userId);

    List<BookmarkJobDto> getSavedJobs();

    void bookmarkJob(Long jobId);

    void removeBookmark(Long jobId);

    List<ProfileDto> getAllCandidateProfiles();

    List<ProfileDto> getAllRecruiterProfiles();
}
