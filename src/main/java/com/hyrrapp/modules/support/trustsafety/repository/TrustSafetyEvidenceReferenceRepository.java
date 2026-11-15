package com.hyrrapp.modules.support.trustsafety.repository;

import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyEvidenceReferenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyEvidenceReferenceRepository extends JpaRepository<TrustSafetyEvidenceReferenceEntity, Long> {

    List<TrustSafetyEvidenceReferenceEntity> findByInvestigationIdOrderByCreatedAtDesc(Long investigationId);

    List<TrustSafetyEvidenceReferenceEntity> findByInvestigationReferenceOrderByCreatedAtDesc(String investigationReference);

    long countByInvestigationId(Long investigationId);
}

