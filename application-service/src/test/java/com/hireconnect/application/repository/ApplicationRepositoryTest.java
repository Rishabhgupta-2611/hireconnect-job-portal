package com.hireconnect.application.repository;

import com.hireconnect.application.entity.Application;
import com.hireconnect.application.enums.ApplicationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ApplicationRepositoryTest {

    @Autowired
    private ApplicationRepository applicationRepository;

    @Test
    void queryMethodsReturnExpectedApplications() {
        UUID recruiterId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();

        Application first = applicationRepository.save(application(101L, candidateId, recruiterId, ApplicationStatus.APPLIED,
                LocalDateTime.now().minusDays(2)));
        Application second = applicationRepository.save(application(101L, UUID.randomUUID(), recruiterId,
                ApplicationStatus.SHORTLISTED, LocalDateTime.now().minusDays(1)));
        Application third = applicationRepository.save(application(202L, candidateId, recruiterId,
                ApplicationStatus.REJECTED, LocalDateTime.now()));

        assertThat(applicationRepository.findAllByCandidateIdOrderByAppliedAtDesc(candidateId))
                .extracting(Application::getApplicationId)
                .containsExactly(third.getApplicationId(), first.getApplicationId());

        assertThat(applicationRepository.findAllByJobIdAndStatusOrderByAppliedAtDesc(101L, ApplicationStatus.SHORTLISTED))
                .singleElement()
                .isEqualTo(second);

        assertThat(applicationRepository.findFirstByJobIdAndCandidateId(101L, candidateId))
                .contains(first);
        assertThat(applicationRepository.existsByJobIdAndCandidateId(101L, candidateId)).isTrue();
        assertThat(applicationRepository.countByJobId(101L)).isEqualTo(2);
        assertThat(applicationRepository.findAllByRecruiterIdAndStatusOrderByAppliedAtDesc(
                recruiterId,
                ApplicationStatus.REJECTED
        )).singleElement().isEqualTo(third);
    }

    private Application application(
            Long jobId,
            UUID candidateId,
            UUID recruiterId,
            ApplicationStatus status,
            LocalDateTime appliedAt
    ) {
        return Application.builder()
                .applicationId(UUID.randomUUID())
                .jobId(jobId)
                .candidateId(candidateId)
                .recruiterId(recruiterId)
                .appliedAt(appliedAt)
                .updatedAt(appliedAt)
                .status(status)
                .coverLetter("Cover letter")
                .resumeUrl("https://cdn.hireconnect.dev/resume.pdf")
                .build();
    }
}
