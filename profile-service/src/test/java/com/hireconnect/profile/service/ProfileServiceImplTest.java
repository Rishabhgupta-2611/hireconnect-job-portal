package com.hireconnect.profile.service;

import com.hireconnect.profile.client.JobServiceClient;
import com.hireconnect.profile.dto.AddressDto;
import com.hireconnect.profile.dto.CandidateProfileRequest;
import com.hireconnect.profile.dto.CandidateProfileResponse;
import com.hireconnect.profile.dto.ProfileEnvelopeResponse;
import com.hireconnect.profile.dto.ResumeUploadResponse;
import com.hireconnect.profile.dto.SavedJobResponse;
import com.hireconnect.profile.entity.CandidateProfile;
import com.hireconnect.profile.entity.RecruiterProfile;
import com.hireconnect.profile.entity.SavedJob;
import com.hireconnect.profile.exception.ProfileNotFoundException;
import com.hireconnect.profile.repository.CandidateProfileRepository;
import com.hireconnect.profile.repository.RecruiterProfileRepository;
import com.hireconnect.profile.repository.SavedJobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {

    @Mock
    private CandidateProfileRepository candidateRepository;

    @Mock
    private RecruiterProfileRepository recruiterRepository;

    @Mock
    private SavedJobRepository savedJobRepository;

    @Mock
    private JobServiceClient jobServiceClient;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private ProfileServiceImpl profileService;

    @Test
    void createCandidateProfilePersistsSkillsAndAddresses() {
        UUID userId = UUID.randomUUID();
        CandidateProfileRequest request = CandidateProfileRequest.builder()
                .fullName("Amit Patel")
                .email("amit.patel@email.com")
                .mobile("7654321098")
                .skills(List.of("Java", "Spring Boot", "Java"))
                .experience(5)
                .addresses(List.of(AddressDto.builder()
                        .houseNo("12A")
                        .street("MG Road")
                        .city("Bangalore")
                        .state("Karnataka")
                        .pincode("560001")
                        .build()))
                .build();

        when(candidateRepository.existsByUserId(userId)).thenReturn(false);
        when(recruiterRepository.existsByUserId(userId)).thenReturn(false);
        when(candidateRepository.save(any(CandidateProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CandidateProfileResponse response = profileService.createCandidateProfile(userId, request);

        ArgumentCaptor<CandidateProfile> captor = ArgumentCaptor.forClass(CandidateProfile.class);
        verify(candidateRepository).save(captor.capture());
        CandidateProfile savedProfile = captor.getValue();

        assertEquals(userId, savedProfile.getUserId());
        assertEquals(List.of("Java", "Spring Boot"), savedProfile.getSkills());
        assertEquals(1, savedProfile.getAddresses().size());
        assertEquals("560001", savedProfile.getAddresses().getFirst().getPincode());
        assertEquals(List.of("Java", "Spring Boot"), response.getSkills());
    }

    @Test
    void getSavedJobsDoesNotCreateProfileWhenMissing() {
        UUID userId = UUID.randomUUID();
        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.empty());

        assertThrows(ProfileNotFoundException.class, () -> profileService.getSavedJobs(userId));

        verify(candidateRepository).findByUserId(userId);
        verify(candidateRepository, never()).save(any(CandidateProfile.class));
    }

    @Test
    void uploadResumeUpdatesStoredMetadata() {
        UUID userId = UUID.randomUUID();
        CandidateProfile profile = candidateProfile(userId);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "resume.pdf",
                "application/pdf",
                "resume".getBytes()
        );

        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(fileStorageService.storeResume(userId, file)).thenReturn(
                new FileStorageService.StoredFile("resume.pdf", "/api/v1/profiles/resumes/" + userId + "/resume.pdf")
        );
        when(candidateRepository.save(profile)).thenReturn(profile);

        ResumeUploadResponse response = profileService.uploadResume(userId, file);

        assertEquals("resume.pdf", response.getResumeName());
        assertEquals("/api/v1/profiles/resumes/" + userId + "/resume.pdf", response.getResumeUrl());
        assertEquals("resume.pdf", profile.getResumeName());
        assertEquals("/api/v1/profiles/resumes/" + userId + "/resume.pdf", profile.getResumeUrl());
        verify(candidateRepository).save(profile);
    }

    @Test
    void saveJobSkipsDuplicateSavedJob() {
        UUID userId = UUID.randomUUID();
        CandidateProfile profile = candidateProfile(userId);

        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(savedJobRepository.existsByCandidateIdAndJobId(userId, 101L)).thenReturn(true);

        profileService.saveJob(userId, 101L);

        verify(savedJobRepository, never()).save(any(SavedJob.class));
        verifyNoInteractions(jobServiceClient);
    }

    @Test
    void saveJobUsesFallbackValuesWhenJobServiceReturnsNull() {
        UUID userId = UUID.randomUUID();
        CandidateProfile profile = candidateProfile(userId);

        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(savedJobRepository.existsByCandidateIdAndJobId(userId, 102L)).thenReturn(false);
        when(jobServiceClient.getJobById(102L)).thenReturn(null);
        when(savedJobRepository.save(any(SavedJob.class))).thenAnswer(invocation -> invocation.getArgument(0));

        profileService.saveJob(userId, 102L);

        ArgumentCaptor<SavedJob> captor = ArgumentCaptor.forClass(SavedJob.class);
        verify(savedJobRepository).save(captor.capture());
        SavedJob savedJob = captor.getValue();

        assertEquals("Unknown Job", savedJob.getJobTitle());
        assertEquals("Unknown Company", savedJob.getCompanyName());
        assertEquals("", savedJob.getLocation());
        assertEquals("", savedJob.getJobType());
        assertEquals("", savedJob.getStatus());
    }

    @Test
    void getSavedJobsEnrichesMissingFieldsFromJobService() {
        UUID userId = UUID.randomUUID();
        CandidateProfile profile = candidateProfile(userId);
        SavedJob savedJob = SavedJob.builder()
                .savedJobId(UUID.randomUUID())
                .candidateId(userId)
                .jobId(103L)
                .savedAt(LocalDateTime.now())
                .build();

        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(savedJobRepository.findByCandidateId(userId)).thenReturn(List.of(savedJob));
        when(jobServiceClient.getJobById(103L)).thenReturn(Map.of(
                "title", "Platform Engineer",
                "company", "HireConnect",
                "location", "Pune",
                "type", "FULL_TIME",
                "skills", List.of("Java", "Kubernetes"),
                "experienceRequired", 5,
                "minSalary", 18_00_000.0,
                "maxSalary", 26_00_000.0
        ));

        List<SavedJobResponse> response = profileService.getSavedJobs(userId);

        assertEquals(1, response.size());
        SavedJobResponse savedJobResponse = response.getFirst();
        assertEquals("Platform Engineer", savedJobResponse.getTitle());
        assertEquals("HireConnect", savedJobResponse.getCompanyName());
        assertEquals("Pune", savedJobResponse.getLocation());
        assertEquals("FULL_TIME", savedJobResponse.getType());
        assertEquals(List.of("Java", "Kubernetes"), savedJobResponse.getSkills());
        assertEquals(5, savedJobResponse.getExperienceRequired());
        assertEquals(18_00_000.0, savedJobResponse.getMinSalary());
        assertEquals(26_00_000.0, savedJobResponse.getMaxSalary());
    }

    @Test
    void getSavedJobsIgnoresJobServiceFailures() {
        UUID userId = UUID.randomUUID();
        CandidateProfile profile = candidateProfile(userId);
        SavedJob savedJob = SavedJob.builder()
                .savedJobId(UUID.randomUUID())
                .candidateId(userId)
                .jobId(104L)
                .jobTitle("Stored Title")
                .companyName("Stored Company")
                .location("Stored Location")
                .jobType("PART_TIME")
                .savedAt(LocalDateTime.now())
                .build();

        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(savedJobRepository.findByCandidateId(userId)).thenReturn(List.of(savedJob));
        when(jobServiceClient.getJobById(104L)).thenThrow(new RuntimeException("job-service unavailable"));

        List<SavedJobResponse> response = profileService.getSavedJobs(userId);

        assertEquals(1, response.size());
        assertEquals("Stored Title", response.getFirst().getTitle());
        assertEquals("Stored Company", response.getFirst().getCompanyName());
        assertEquals("Stored Location", response.getFirst().getLocation());
        assertEquals("PART_TIME", response.getFirst().getType());
    }

    @Test
    void findProfileFallsBackToRecruiterLookupByMobile() {
        UUID userId = UUID.randomUUID();
        RecruiterProfile recruiterProfile = recruiterProfile(userId);

        when(candidateRepository.findByMobile("9876543210")).thenReturn(Optional.empty());
        when(recruiterRepository.findByMobile("9876543210")).thenReturn(Optional.of(recruiterProfile));

        ProfileEnvelopeResponse response = profileService.findProfile(null, "9876543210");

        assertEquals("RECRUITER", response.getRole());
        assertEquals(userId, response.getRecruiterProfile().getUserId());
    }

    @Test
    void findProfileRequiresEmailOrMobile() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> profileService.findProfile(null, " ")
        );

        assertEquals("Either email or mobile must be provided", exception.getMessage());
    }

    @Test
    void deleteCandidateProfileRemovesSavedJobsAndProfile() {
        UUID userId = UUID.randomUUID();
        CandidateProfile profile = candidateProfile(userId);
        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(profile));

        profileService.deleteCandidateProfile(userId);

        verify(savedJobRepository).deleteAllByCandidateId(userId);
        verify(candidateRepository).delete(profile);
    }

    @Test
    void getOwnProfileReturnsEmptyEnvelopeWhenNoProfileExists() {
        UUID userId = UUID.randomUUID();
        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.empty());
        when(recruiterRepository.findByUserId(userId)).thenReturn(Optional.empty());

        ProfileEnvelopeResponse response = profileService.getOwnProfile(userId);

        assertFalse(response.getRole() != null);
        assertTrue(response.getCandidateProfile() == null);
        assertTrue(response.getRecruiterProfile() == null);
    }

    private CandidateProfile candidateProfile(UUID userId) {
        return CandidateProfile.builder()
                .profileId(UUID.randomUUID())
                .userId(userId)
                .fullName("Amit Patel")
                .email("amit.patel@email.com")
                .mobile("9876543210")
                .skills(List.of("Java"))
                .experience(5)
                .resumeUrl("")
                .resumeName("")
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    private RecruiterProfile recruiterProfile(UUID userId) {
        return RecruiterProfile.builder()
                .profileId(UUID.randomUUID())
                .userId(userId)
                .fullName("Riya Sharma")
                .email("riya.sharma@hireconnect.com")
                .mobile("9876543210")
                .companyName("HireConnect")
                .industry("Recruitment")
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }
}
