package com.hyrrapp.modules.support.trustsafety.evidence.repository;

import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEvidenceItemEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrustSafetyEvidenceItemRepository extends JpaRepository<TrustSafetyEvidenceItemEntity, Long> {

    Optional<TrustSafetyEvidenceItemEntity> findByEvidenceReference(String evidenceReference);

    List<TrustSafetyEvidenceItemEntity> findByInvestigationId(Long investigationId);

    List<TrustSafetyEvidenceItemEntity> findByInvestigationIdAndStatus(Long investigationId, String status);

    List<TrustSafetyEvidenceItemEntity> findByInvestigationIdAndSensitivityLevel(Long investigationId, String sensitivityLevel);

    List<TrustSafetyEvidenceItemEntity> findByInvestigationIdAndEvidenceType(Long investigationId, String evidenceType);

    Page<TrustSafetyEvidenceItemEntity> findByInvestigationId(Long investigationId, Pageable pageable);

    long countByInvestigationId(Long investigationId);

    long countByStatus(String status);

    long countByIsVerifiedTrue();

    long countByIsVerifiedFalse();
}

