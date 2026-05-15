package com.hireconnect.interview.repository;

import com.hireconnect.interview.entity.Interview;
import com.hireconnect.interview.enums.InterviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface InterviewRepository extends JpaRepository<Interview, UUID> {

    List<Interview> findAllByOrderByScheduledAtAsc();

    List<Interview> findAllByCandidateIdOrderByScheduledAtAsc(UUID candidateId);

    List<Interview> findAllByRecruiterIdOrderByScheduledAtAsc(UUID recruiterId);

    List<Interview> findByApplicationId(UUID applicationId);

    List<Interview> findByStatus(InterviewStatus status);

    List<Interview> findByScheduledAtBetween(LocalDateTime start, LocalDateTime end);

    List<Interview> findByRecruiterIdAndStatus(UUID recruiterId, InterviewStatus status);

    List<Interview> findByCandidateIdAndStatus(UUID candidateId, InterviewStatus status);

    boolean existsByApplicationIdAndStatusNotIn(
            UUID applicationId,
            Collection<InterviewStatus> statuses
    );

    boolean existsByRecruiterIdAndScheduledAtAndStatusNotIn(
            UUID recruiterId,
            LocalDateTime scheduledAt,
            Collection<InterviewStatus> statuses
    );

    boolean existsByRecruiterIdAndScheduledAtAndInterviewIdNotAndStatusNotIn(
            UUID recruiterId,
            LocalDateTime scheduledAt,
            UUID interviewId,
            Collection<InterviewStatus> statuses
    );
}
