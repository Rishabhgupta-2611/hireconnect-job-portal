package com.hireconnect.application.repository;

import com.hireconnect.application.entity.Application;
import com.hireconnect.application.enums.ApplicationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    List<Application> findAllByOrderByAppliedAtDesc();

    List<Application> findAllByCandidateIdOrderByAppliedAtDesc(UUID candidateId);

    List<Application> findAllByJobIdOrderByAppliedAtDesc(Long jobId);

    List<Application> findAllByStatusOrderByAppliedAtDesc(ApplicationStatus status);

    List<Application> findAllByJobIdAndStatusOrderByAppliedAtDesc(Long jobId, ApplicationStatus status);

    Optional<Application> findByJobIdAndCandidateId(Long jobId, UUID candidateId);

    Optional<Application> findFirstByJobIdAndCandidateId(Long jobId, UUID candidateId);

    boolean existsByJobIdAndCandidateId(Long jobId, UUID candidateId);

    long countByJobId(Long jobId);

    List<Application> findAllByRecruiterIdOrderByAppliedAtDesc(UUID recruiterId);

    List<Application> findAllByRecruiterIdAndStatusOrderByAppliedAtDesc(UUID recruiterId, ApplicationStatus status);
}
