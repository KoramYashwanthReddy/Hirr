package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationStage;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationStageRepository extends JpaRepository<VerificationStage, Long> {

    List<VerificationStage> findByVerificationCaseIdOrderBySequenceAsc(Long verificationCaseId);

    Optional<VerificationStage> findByVerificationCaseIdAndStageType(Long verificationCaseId, VerificationStageType stageType);

    Optional<VerificationStage> findByVerificationCaseIdAndStageKey(Long verificationCaseId, String stageKey);

    Optional<VerificationStage> findByVerificationCaseIdAndSequence(Long verificationCaseId, Integer sequence);

    boolean existsByVerificationCaseId(Long verificationCaseId);
}
