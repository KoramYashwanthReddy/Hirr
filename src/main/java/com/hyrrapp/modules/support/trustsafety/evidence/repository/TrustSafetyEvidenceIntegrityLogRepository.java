package com.hyrrapp.modules.support.trustsafety.evidence.repository;

import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEvidenceIntegrityLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyEvidenceIntegrityLogRepository extends JpaRepository<TrustSafetyEvidenceIntegrityLogEntity, Long> {

    List<TrustSafetyEvidenceIntegrityLogEntity> findByEvidenceIdOrderByVerifiedAtDesc(Long evidenceId);

    List<TrustSafetyEvidenceIntegrityLogEntity> findByEvidenceReferenceOrderByVerifiedAtDesc(String evidenceReference);

    long countByVerificationStatus(String verificationStatus);
}

