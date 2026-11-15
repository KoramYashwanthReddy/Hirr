package com.hyrrapp.modules.support.trustsafety.evidence.repository;

import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEvidenceHandlingHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyEvidenceHandlingHistoryRepository extends JpaRepository<TrustSafetyEvidenceHandlingHistoryEntity, Long> {

    List<TrustSafetyEvidenceHandlingHistoryEntity> findByEvidenceIdOrderByCreatedAtDesc(Long evidenceId);

    List<TrustSafetyEvidenceHandlingHistoryEntity> findByEvidenceReferenceOrderByCreatedAtDesc(String evidenceReference);
}

