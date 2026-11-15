package com.hyrrapp.modules.support.technical.problem.repository;

import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemDetectionCandidateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportProblemDetectionCandidateRepository extends JpaRepository<SupportProblemDetectionCandidateEntity, Long> {

    Optional<SupportProblemDetectionCandidateEntity> findByDetectionReference(String detectionReference);

    Optional<SupportProblemDetectionCandidateEntity> findByDetectionKey(String detectionKey);

    List<SupportProblemDetectionCandidateEntity> findByStatus(String status);

    List<SupportProblemDetectionCandidateEntity> findAllByOrderByCreatedAtDesc();

    long countByStatus(String status);
}
