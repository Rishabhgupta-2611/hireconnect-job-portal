package com.hireconnect.interview.repository;

import com.hireconnect.interview.entity.Interview;
import com.hireconnect.interview.enums.InterviewMode;
import com.hireconnect.interview.enums.InterviewStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.cloud.compatibility-verifier.enabled=false"
})
class InterviewRepositoryTest {

    @Autowired
    private InterviewRepository interviewRepository;

    @Test
    void repositoryQueriesReturnCandidateRecruiterAndStatusViews() {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        UUID secondApplicationId = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();

        Interview first = interviewRepository.save(interview(candidateId, recruiterId, UUID.randomUUID(), now.plusDays(1), InterviewStatus.SCHEDULED));
        Interview second = interviewRepository.save(interview(candidateId, recruiterId, secondApplicationId, now.plusDays(2), InterviewStatus.CONFIRMED));

        assertThat(interviewRepository.findAllByOrderByScheduledAtAsc()).containsExactly(first, second);
        assertThat(interviewRepository.findAllByCandidateIdOrderByScheduledAtAsc(candidateId)).containsExactly(first, second);
        assertThat(interviewRepository.findAllByRecruiterIdOrderByScheduledAtAsc(recruiterId)).containsExactly(first, second);
        assertThat(interviewRepository.findByApplicationId(secondApplicationId)).containsExactly(second);
        assertThat(interviewRepository.findByStatus(InterviewStatus.CONFIRMED)).containsExactly(second);
        assertThat(interviewRepository.findByRecruiterIdAndStatus(recruiterId, InterviewStatus.SCHEDULED)).containsExactly(first);
        assertThat(interviewRepository.findByCandidateIdAndStatus(candidateId, InterviewStatus.CONFIRMED)).containsExactly(second);
    }

    @Test
    void repositoryRangeAndExistenceChecksRespectTerminalStatuses() {
        UUID candidateId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        LocalDateTime slot = LocalDateTime.now().plusDays(3).withNano(0);

        Interview active = interviewRepository.save(interview(candidateId, recruiterId, applicationId, slot, InterviewStatus.SCHEDULED));
        Interview cancelled = interviewRepository.save(interview(candidateId, recruiterId, UUID.randomUUID(), slot.plusDays(1), InterviewStatus.CANCELLED));

        assertThat(interviewRepository.findByScheduledAtBetween(slot.minusHours(1), slot.plusHours(1))).containsExactly(active);
        assertThat(interviewRepository.existsByApplicationIdAndStatusNotIn(applicationId, Set.of(InterviewStatus.CANCELLED, InterviewStatus.COMPLETED))).isTrue();
        assertThat(interviewRepository.existsByRecruiterIdAndScheduledAtAndStatusNotIn(
                recruiterId, slot, Set.of(InterviewStatus.CANCELLED, InterviewStatus.COMPLETED))).isTrue();
        assertThat(interviewRepository.existsByRecruiterIdAndScheduledAtAndInterviewIdNotAndStatusNotIn(
                recruiterId, slot, cancelled.getInterviewId(), Set.of(InterviewStatus.CANCELLED, InterviewStatus.COMPLETED))).isTrue();
        assertThat(interviewRepository.existsByApplicationIdAndStatusNotIn(
                cancelled.getApplicationId(), Set.of(InterviewStatus.CANCELLED, InterviewStatus.COMPLETED))).isFalse();
    }

    private Interview interview(
            UUID candidateId,
            UUID recruiterId,
            UUID applicationId,
            LocalDateTime scheduledAt,
            InterviewStatus status
    ) {
        return Interview.builder()
                .applicationId(applicationId)
                .candidateId(candidateId)
                .recruiterId(recruiterId)
                .scheduledAt(scheduledAt)
                .mode(InterviewMode.ONLINE)
                .meetingLink("https://meet.hireconnect.dev/" + applicationId)
                .status(status)
                .notes("Technical interview")
                .build();
    }
}
