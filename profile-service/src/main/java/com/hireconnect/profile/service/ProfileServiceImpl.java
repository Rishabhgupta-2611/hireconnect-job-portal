package com.hireconnect.profile.service;

import com.hireconnect.profile.client.JobServiceClient;
import com.hireconnect.profile.dto.AddressDto;
import com.hireconnect.profile.dto.CandidateProfileRequest;
import com.hireconnect.profile.dto.CandidateProfileResponse;
import com.hireconnect.profile.dto.ProfileEnvelopeResponse;
import com.hireconnect.profile.dto.RecruiterProfileRequest;
import com.hireconnect.profile.dto.RecruiterProfileResponse;
import com.hireconnect.profile.dto.ResumeUploadResponse;
import com.hireconnect.profile.dto.SavedJobResponse;
import com.hireconnect.profile.entity.Address;
import com.hireconnect.profile.entity.CandidateProfile;
import com.hireconnect.profile.entity.RecruiterProfile;
import com.hireconnect.profile.entity.SavedJob;
import com.hireconnect.profile.exception.ProfileAlreadyExistsException;
import com.hireconnect.profile.exception.ProfileNotFoundException;
import com.hireconnect.profile.repository.CandidateProfileRepository;
import com.hireconnect.profile.repository.RecruiterProfileRepository;
import com.hireconnect.profile.repository.SavedJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileServiceImpl implements ProfileService {

    private final CandidateProfileRepository candidateRepository;
    private final RecruiterProfileRepository recruiterRepository;
    private final SavedJobRepository savedJobRepository;
    private final JobServiceClient jobServiceClient;
    private final FileStorageService fileStorageService;

    @Override
    @Transactional
    public CandidateProfileResponse createCandidateProfile(UUID userId, CandidateProfileRequest request) {
        ensureNoProfileExists(userId);
        CandidateProfile profile = CandidateProfile.builder()
                .userId(userId)
                .active(true)
                .resumeUrl("")
                .resumeName("")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        applyCandidateUpdates(profile, request);
        return mapCandidate(candidateRepository.save(profile));
    }

    @Override
    @Transactional
    public RecruiterProfileResponse createRecruiterProfile(UUID userId, RecruiterProfileRequest request) {
        ensureNoProfileExists(userId);
        RecruiterProfile profile = RecruiterProfile.builder()
                .userId(userId)
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        applyRecruiterUpdates(profile, request);
        return mapRecruiter(recruiterRepository.save(profile));
    }

    @Override
    public ProfileEnvelopeResponse getOwnProfile(UUID userId) {
        return candidateRepository.findByUserId(userId)
                .map(this::toEnvelope)
                .orElseGet(() -> recruiterRepository.findByUserId(userId)
                        .map(this::toEnvelope)
                        .orElseThrow(() -> new ProfileNotFoundException("Profile not found for userId: " + userId)));
    }

    @Override
    public CandidateProfileResponse getCandidateProfile(UUID userId) {
        return mapCandidate(candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Candidate profile not found for userId: " + userId)));
    }

    @Override
    public RecruiterProfileResponse getRecruiterProfile(UUID userId) {
        return mapRecruiter(recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Recruiter profile not found for userId: " + userId)));
    }

    @Override
    public ProfileEnvelopeResponse getProfileByProfileId(UUID profileId) {
        return candidateRepository.findById(profileId)
                .map(this::toEnvelope)
                .orElseGet(() -> recruiterRepository.findById(profileId)
                        .map(this::toEnvelope)
                        .orElseThrow(() -> new ProfileNotFoundException("Profile not found for profileId: " + profileId)));
    }

    @Override
    public ProfileEnvelopeResponse findProfile(String email, String mobile) {
        if (email != null && !email.isBlank()) {
            return candidateRepository.findByEmail(email)
                    .map(this::toEnvelope)
                    .orElseGet(() -> recruiterRepository.findByEmail(email)
                            .map(this::toEnvelope)
                            .orElseThrow(() -> new ProfileNotFoundException("Profile not found for email: " + email)));
        }

        if (mobile != null && !mobile.isBlank()) {
            return candidateRepository.findByMobile(mobile)
                    .map(this::toEnvelope)
                    .orElseGet(() -> recruiterRepository.findByMobile(mobile)
                            .map(this::toEnvelope)
                            .orElseThrow(() -> new ProfileNotFoundException("Profile not found for mobile: " + mobile)));
        }

        throw new IllegalArgumentException("Either email or mobile must be provided");
    }

    @Override
    @Transactional
    public CandidateProfileResponse updateCandidateProfile(UUID userId, CandidateProfileRequest request) {
        CandidateProfile profile = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Candidate profile not found for userId: " + userId));
        applyCandidateUpdates(profile, request);
        profile.setUpdatedAt(LocalDateTime.now());
        return mapCandidate(candidateRepository.save(profile));
    }

    @Override
    @Transactional
    public RecruiterProfileResponse updateRecruiterProfile(UUID userId, RecruiterProfileRequest request) {
        RecruiterProfile profile = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Recruiter profile not found for userId: " + userId));
        applyRecruiterUpdates(profile, request);
        profile.setUpdatedAt(LocalDateTime.now());
        return mapRecruiter(recruiterRepository.save(profile));
    }

    @Override
    @Transactional
    public void deleteCandidateProfile(UUID userId) {
        CandidateProfile profile = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Candidate profile not found for userId: " + userId));
        savedJobRepository.deleteAllByCandidateId(profile.getUserId());
        candidateRepository.delete(profile);
    }

    @Override
    @Transactional
    public void deleteRecruiterProfile(UUID userId) {
        RecruiterProfile profile = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Recruiter profile not found for userId: " + userId));
        recruiterRepository.delete(profile);
    }

    @Override
    public List<CandidateProfileResponse> getAllCandidateProfiles() {
        return candidateRepository.findAll()
                .stream()
                .map(this::mapCandidate)
                .toList();
    }

    @Override
    public List<RecruiterProfileResponse> getAllRecruiterProfiles() {
        return recruiterRepository.findAll()
                .stream()
                .map(this::mapRecruiter)
                .toList();
    }

    @Override
    @Transactional
    public ResumeUploadResponse uploadResume(UUID userId, MultipartFile file) {
        CandidateProfile profile = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Candidate profile not found for userId: " + userId));

        FileStorageService.StoredFile storedFile = fileStorageService.storeResume(userId, file);
        profile.setResumeUrl(storedFile.publicUrl());
        profile.setResumeName(storedFile.originalFilename());
        profile.setUpdatedAt(LocalDateTime.now());
        candidateRepository.save(profile);

        return ResumeUploadResponse.builder()
                .resumeUrl(storedFile.publicUrl())
                .resumeName(storedFile.originalFilename())
                .build();
    }

    @Override
    public List<SavedJobResponse> getSavedJobs(UUID userId) {
        CandidateProfile profile = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Candidate profile not found for userId: " + userId));

        return savedJobRepository.findByCandidateId(profile.getUserId())
                .stream()
                .map(this::mapSavedJob)
                .toList();
    }

    @Override
    @Transactional
    public void saveJob(UUID userId, Long jobId) {
        CandidateProfile profile = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Candidate profile not found for userId: " + userId));

        if (savedJobRepository.existsByCandidateIdAndJobId(profile.getUserId(), jobId)) {
            return;
        }

        Map<String, Object> jobDetails = jobServiceClient.getJobById(jobId);
        SavedJob savedJob = SavedJob.builder()
                .candidateId(profile.getUserId())
                .jobId(jobId)
                .jobTitle(jobDetails != null ? (String) jobDetails.get("title") : "Unknown Job")
                .companyName(jobDetails != null ? (String) jobDetails.get("companyName") : "Unknown Company")
                .location(jobDetails != null ? (String) jobDetails.get("location") : "")
                .jobType(jobDetails != null ? (String) jobDetails.get("type") : "")
                .status(jobDetails != null ? (String) jobDetails.get("status") : "")
                .savedAt(LocalDateTime.now())
                .build();

        savedJobRepository.save(savedJob);
    }

    @Override
    @Transactional
    public void unsaveJob(UUID userId, Long jobId) {
        CandidateProfile profile = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Candidate profile not found for userId: " + userId));
        savedJobRepository.deleteByCandidateIdAndJobId(profile.getUserId(), jobId);
    }

    private void ensureNoProfileExists(UUID userId) {
        if (candidateRepository.existsByUserId(userId) || recruiterRepository.existsByUserId(userId)) {
            throw new ProfileAlreadyExistsException("Profile already exists for userId: " + userId);
        }
    }

    private void applyCandidateUpdates(CandidateProfile profile, CandidateProfileRequest request) {
        profile.setFullName(request.getFullName());
        profile.setEmail(request.getEmail());
        profile.setMobile(request.getMobile());
        profile.setLocation(request.getLocation());
        profile.setBio(request.getBio());
        profile.setSkills(normalizeSkills(request.getSkills()));
        profile.setExperience(request.getExperience() == null ? 0 : request.getExperience());
        profile.setAddresses(mapAddresses(request.getAddresses()));
    }

    private void applyRecruiterUpdates(RecruiterProfile profile, RecruiterProfileRequest request) {
        profile.setFullName(request.getFullName());
        profile.setEmail(request.getEmail());
        profile.setMobile(request.getMobile());
        profile.setCompanyName(request.getCompanyName());
        profile.setCompanySize(request.getCompanySize());
        profile.setIndustry(request.getIndustry());
        profile.setWebsite(request.getWebsite());
        profile.setOfficeLocation(request.getOfficeLocation());
    }

    private List<String> normalizeSkills(List<String> incomingSkills) {
        if (incomingSkills == null || incomingSkills.isEmpty()) {
            return new ArrayList<>();
        }

        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String skill : incomingSkills) {
            if (skill == null) {
                continue;
            }
            String trimmed = skill.trim();
            if (!trimmed.isEmpty()) {
                normalized.add(trimmed);
            }
        }
        return new ArrayList<>(normalized);
    }

    private List<Address> mapAddresses(List<AddressDto> addresses) {
        if (addresses == null || addresses.isEmpty()) {
            return new ArrayList<>();
        }

        return addresses.stream()
                .map(address -> Address.builder()
                        .houseNo(address.getHouseNo())
                        .street(address.getStreet())
                        .city(address.getCity())
                        .state(address.getState())
                        .pincode(address.getPincode())
                        .build())
                .toList();
    }

    private List<AddressDto> mapAddressDtos(List<Address> addresses) {
        if (addresses == null || addresses.isEmpty()) {
            return List.of();
        }

        return addresses.stream()
                .map(address -> AddressDto.builder()
                        .houseNo(address.getHouseNo())
                        .street(address.getStreet())
                        .city(address.getCity())
                        .state(address.getState())
                        .pincode(address.getPincode())
                        .build())
                .toList();
    }

    private SavedJobResponse mapSavedJob(SavedJob savedJob) {
        SavedJobResponse response = SavedJobResponse.builder()
                .savedJobId(savedJob.getSavedJobId())
                .jobId(savedJob.getJobId())
                .jobTitle(savedJob.getJobTitle())
                .title(savedJob.getJobTitle())
                .companyName(savedJob.getCompanyName())
                .location(savedJob.getLocation())
                .type(savedJob.getJobType())
                .status(savedJob.getStatus())
                .savedAt(savedJob.getSavedAt())
                .build();

        try {
            Map<String, Object> job = jobServiceClient.getJobById(savedJob.getJobId());
            if (job == null || job.isEmpty()) {
                return response;
            }

            if (response.getTitle() == null) {
                Object title = job.get("title");
                if (title != null) {
                    response.setTitle(title.toString());
                    response.setJobTitle(title.toString());
                }
            }

            if (response.getCompanyName() == null) {
                Object company = job.get("companyName");
                if (company == null) {
                    company = job.get("company");
                }
                if (company != null) {
                    response.setCompanyName(company.toString());
                }
            }

            if (response.getLocation() == null) {
                Object location = job.get("location");
                if (location != null) {
                    response.setLocation(location.toString());
                }
            }

            if (response.getType() == null) {
                Object type = job.get("type");
                if (type != null) {
                    response.setType(type.toString());
                }
            }

            Object skills = job.get("skills");
            if (skills instanceof List<?> skillList) {
                response.setSkills(skillList.stream().map(String::valueOf).toList());
            }

            Object experienceRequired = job.get("experienceRequired");
            if (experienceRequired instanceof Number number) {
                response.setExperienceRequired(number.intValue());
            }

            Object minSalary = job.get("minSalary");
            if (minSalary instanceof Number number) {
                response.setMinSalary(number.doubleValue());
            }

            Object maxSalary = job.get("maxSalary");
            if (maxSalary instanceof Number number) {
                response.setMaxSalary(number.doubleValue());
            }
        } catch (Exception ignored) {
            // Saved jobs remain readable even when the job-service is unavailable.
        }

        return response;
    }

    private CandidateProfileResponse mapCandidate(CandidateProfile profile) {
        return CandidateProfileResponse.builder()
                .profileId(profile.getProfileId())
                .userId(profile.getUserId())
                .role("CANDIDATE")
                .fullName(profile.getFullName())
                .email(profile.getEmail())
                .mobile(profile.getMobile())
                .location(profile.getLocation())
                .bio(profile.getBio())
                .skills(profile.getSkills() == null ? List.of() : List.copyOf(profile.getSkills()))
                .experience(profile.getExperience())
                .resumeUrl(profile.getResumeUrl())
                .resumeName(profile.getResumeName())
                .addresses(mapAddressDtos(profile.getAddresses()))
                .active(profile.isActive())
                .createdAt(profile.getCreatedAt())
                .updatedAt(profile.getUpdatedAt())
                .build();
    }

    private RecruiterProfileResponse mapRecruiter(RecruiterProfile profile) {
        return RecruiterProfileResponse.builder()
                .profileId(profile.getProfileId())
                .userId(profile.getUserId())
                .role("RECRUITER")
                .fullName(profile.getFullName())
                .email(profile.getEmail())
                .mobile(profile.getMobile())
                .companyName(profile.getCompanyName())
                .companySize(profile.getCompanySize())
                .industry(profile.getIndustry())
                .website(profile.getWebsite())
                .officeLocation(profile.getOfficeLocation())
                .active(profile.isActive())
                .createdAt(profile.getCreatedAt())
                .updatedAt(profile.getUpdatedAt())
                .build();
    }

    private ProfileEnvelopeResponse toEnvelope(CandidateProfile profile) {
        return ProfileEnvelopeResponse.builder()
                .role("CANDIDATE")
                .candidateProfile(mapCandidate(profile))
                .build();
    }

    private ProfileEnvelopeResponse toEnvelope(RecruiterProfile profile) {
        return ProfileEnvelopeResponse.builder()
                .role("RECRUITER")
                .recruiterProfile(mapRecruiter(profile))
                .build();
    }
}
