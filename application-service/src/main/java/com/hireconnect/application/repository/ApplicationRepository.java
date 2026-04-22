package com.hireconnect.application.repository;

import com.hireconnect.application.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    List<Application> findAllByOrderByAppliedAtDesc();

    List<Application> findAllByCandidateIdOrderByAppliedAtDesc(UUID candidateId);

    List<Application> findAllByJobIdOrderByAppliedAtDesc(Long jobId);

    Optional<Application> findByJobIdAndCandidateId(Long jobId, UUID candidateId);

    boolean existsByJobIdAndCandidateId(Long jobId, UUID candidateId);
}
