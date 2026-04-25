package com.hireconnect.web.service.imp;

import com.hireconnect.web.client.ProfileClient;
import com.hireconnect.web.dto.BookmarkJobDto;
import com.hireconnect.web.dto.CandidateProfileRequestDto;
import com.hireconnect.web.dto.ProfileDto;
import com.hireconnect.web.dto.ProfileEnvelopeDto;
import com.hireconnect.web.dto.RecruiterProfileRequestDto;
import com.hireconnect.web.dto.RegisterRequest;
import com.hireconnect.web.enums.UserRole;
import com.hireconnect.web.enums.UserStatus;
import com.hireconnect.web.exception.BadRequestException;
import com.hireconnect.web.exception.ResourceNotFoundException;
import com.hireconnect.web.exception.ServiceUnavailableException;
import com.hireconnect.web.service.ProfileService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProfileServiceImp implements ProfileService {

    private final ProfileClient profileClient;

    @Override
    public ProfileDto bootstrapCurrentUserProfile(RegisterRequest request) {
        try {
            ProfileDto profile = "RECRUITER".equalsIgnoreCase(request.getRole())
                    ? profileClient.createRecruiterProfile(
                    RecruiterProfileRequestDto.builder()
                            .fullName(request.getFullName())
                            .email(request.getEmail())
                            .mobile(request.getMobileNumber())
                            .build()
            )
                    : profileClient.createCandidateProfile(
                    CandidateProfileRequestDto.builder()
                            .fullName(request.getFullName())
                            .email(request.getEmail())
                            .mobile(request.getMobileNumber())
                            .skills(List.of())
                            .addresses(List.of())
                            .build()
            );

            return enrichProfile(profile, UserRole.valueOf(request.getRole()));
        } catch (FeignException.Conflict ex) {
            return getCurrentProfile();
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("Your account was created, but the profile details were invalid.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to create the profile right now.");
        }
    }

    @Override
    public ProfileDto getCurrentProfile() {
        try {
            return flattenProfileEnvelope(profileClient.getMyProfile());
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Profile not found for the signed-in user.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load the current profile.");
        }
    }

    @Override
    public ProfileDto getCandidateProfile(UUID userId) {
        try {
            return enrichProfile(profileClient.getCandidateProfile(userId), UserRole.CANDIDATE);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Candidate profile not found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load the candidate profile.");
        }
    }

    @Override
    public ProfileDto getRecruiterProfile(UUID userId) {
        try {
            return enrichProfile(profileClient.getRecruiterProfile(userId), UserRole.RECRUITER);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Recruiter profile not found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load the recruiter profile.");
        }
    }

    @Override
    public List<BookmarkJobDto> getSavedJobs() {
        try {
            return profileClient.getSavedJobs();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load bookmarked jobs.");
        }
    }

    @Override
    public void bookmarkJob(Long jobId) {
        try {
            profileClient.saveJob(jobId);
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("This job could not be bookmarked.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to bookmark the selected job.");
        }
    }

    @Override
    public void removeBookmark(Long jobId) {
        try {
            profileClient.unsaveJob(jobId);
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to remove the bookmark right now.");
        }
    }

    @Override
    public List<ProfileDto> getAllCandidateProfiles() {
        try {
            return profileClient.getAllCandidateProfiles()
                    .stream()
                    .map(profile -> enrichProfile(profile, UserRole.CANDIDATE))
                    .toList();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load candidate profiles.");
        }
    }

    @Override
    public List<ProfileDto> getAllRecruiterProfiles() {
        try {
            return profileClient.getAllRecruiterProfiles()
                    .stream()
                    .map(profile -> enrichProfile(profile, UserRole.RECRUITER))
                    .toList();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load recruiter profiles.");
        }
    }

    private ProfileDto flattenProfileEnvelope(ProfileEnvelopeDto envelope) {
        if (envelope == null) {
            throw new ResourceNotFoundException("Profile not found.");
        }

        if ("CANDIDATE".equalsIgnoreCase(envelope.getRole()) && envelope.getCandidateProfile() != null) {
            return enrichProfile(envelope.getCandidateProfile(), UserRole.CANDIDATE);
        }

        if ("RECRUITER".equalsIgnoreCase(envelope.getRole()) && envelope.getRecruiterProfile() != null) {
            return enrichProfile(envelope.getRecruiterProfile(), UserRole.RECRUITER);
        }

        throw new ResourceNotFoundException("Profile details are incomplete.");
    }

    private ProfileDto enrichProfile(ProfileDto profile, UserRole role) {
        profile.setRole(role);
        profile.setStatus(profile.isActive() ? UserStatus.ACTIVE : UserStatus.SUSPENDED);
        return profile;
    }
}
