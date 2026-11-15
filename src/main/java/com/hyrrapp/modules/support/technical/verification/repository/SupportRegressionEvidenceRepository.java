package com.hyrrapp.modules.support.technical.verification.repository;

import com.hyrrapp.modules.support.technical.verification.entity.SupportRegressionEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRegressionEvidenceRepository extends JpaRepository<SupportRegressionEvidenceEntity, Long> {

    Optional<SupportRegressionEvidenceEntity> findByEvidenceReference(String evidenceReference);

    List<SupportRegressionEvidenceEntity> findByResolutionIdOrderByCreatedAtDesc(Long resolutionId);

    List<SupportRegressionEvidenceEntity> findByCriterionIdOrderByCreatedAtDesc(Long criterionId);

    long countByResolutionId(Long resolutionId);

    long countByResolutionIdAndReviewStatus(Long resolutionId, String reviewStatus);
}

