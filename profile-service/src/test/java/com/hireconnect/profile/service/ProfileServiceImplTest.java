package com.hireconnect.profile.service;

import com.hireconnect.profile.client.JobServiceClient;
import com.hireconnect.profile.dto.AddressDto;
import com.hireconnect.profile.dto.CandidateProfileRequest;
import com.hireconnect.profile.dto.CandidateProfileResponse;
import com.hireconnect.profile.entity.CandidateProfile;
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

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
}
