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
