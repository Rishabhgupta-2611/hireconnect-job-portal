package com.hireconnect.profile.repository;

import com.hireconnect.profile.entity.Address;
import com.hireconnect.profile.entity.CandidateProfile;
import com.hireconnect.profile.entity.RecruiterProfile;
import com.hireconnect.profile.entity.SavedJob;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.cloud.compatibility-verifier.enabled=false"
})
class ProfileRepositoryTest {

    @Autowired
    private CandidateProfileRepository candidateProfileRepository;

    @Autowired
    private RecruiterProfileRepository recruiterProfileRepository;

    @Autowired
    private SavedJobRepository savedJobRepository;

    @Test
    void candidateAndRecruiterQueriesReturnExpectedProfiles() {
        UUID candidateUserId = UUID.randomUUID();
        UUID recruiterUserId = UUID.randomUUID();

        CandidateProfile candidateProfile = candidateProfileRepository.save(CandidateProfile.builder()
                .userId(candidateUserId)
                .fullName("Amit Patel")
                .email("amit.patel@hireconnect.com")
                .mobile("9876543210")
                .skills(List.of("Java", "Spring Boot"))
                .addresses(List.of(Address.builder()
                        .houseNo("12A")
                        .street("MG Road")
                        .city("Bengaluru")
                        .state("Karnataka")
                        .pincode("560001")
                        .build()))
                .experience(5)
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());

        RecruiterProfile recruiterProfile = recruiterProfileRepository.save(RecruiterProfile.builder()
                .userId(recruiterUserId)
                .fullName("Riya Sharma")
                .email("riya.sharma@hireconnect.com")
                .mobile("9123456789")
                .companyName("HireConnect")
                .industry("Recruitment")
                .officeLocation("Mumbai")
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());

        assertThat(candidateProfileRepository.findByUserId(candidateUserId)).contains(candidateProfile);
        assertThat(candidateProfileRepository.findByEmail("amit.patel@hireconnect.com")).contains(candidateProfile);
        assertThat(candidateProfileRepository.findByMobile("9876543210")).contains(candidateProfile);
        assertThat(candidateProfileRepository.findByProfileId(candidateProfile.getProfileId())).contains(candidateProfile);
        assertThat(candidateProfileRepository.existsByUserId(candidateUserId)).isTrue();

        assertThat(recruiterProfileRepository.findByUserId(recruiterUserId)).contains(recruiterProfile);
        assertThat(recruiterProfileRepository.findByEmail("riya.sharma@hireconnect.com")).contains(recruiterProfile);
        assertThat(recruiterProfileRepository.findByMobile("9123456789")).contains(recruiterProfile);
        assertThat(recruiterProfileRepository.findByProfileId(recruiterProfile.getProfileId())).contains(recruiterProfile);
        assertThat(recruiterProfileRepository.existsByUserId(recruiterUserId)).isTrue();
    }

    @Test
    void savedJobQueriesLookupAndDeleteByCandidateAndJob() {
        UUID candidateId = UUID.randomUUID();
        SavedJob savedJob = savedJobRepository.save(SavedJob.builder()
                .candidateId(candidateId)
                .jobId(501L)
                .jobTitle("Platform Engineer")
                .companyName("HireConnect")
                .location("Pune")
                .jobType("FULL_TIME")
                .status("OPEN")
                .savedAt(LocalDateTime.now())
                .build());

        assertThat(savedJobRepository.findByCandidateId(candidateId)).containsExactly(savedJob);
        assertThat(savedJobRepository.findByCandidateIdAndJobId(candidateId, 501L)).contains(savedJob);
        assertThat(savedJobRepository.existsByCandidateIdAndJobId(candidateId, 501L)).isTrue();

        savedJobRepository.deleteByCandidateIdAndJobId(candidateId, 501L);

        assertThat(savedJobRepository.findByCandidateId(candidateId)).isEmpty();
        assertThat(savedJobRepository.findByCandidateIdAndJobId(candidateId, 501L)).isEmpty();
    }
}
