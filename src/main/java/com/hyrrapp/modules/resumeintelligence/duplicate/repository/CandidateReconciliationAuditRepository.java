package com.hyrrapp.modules.resumeintelligence.duplicate.repository;

import com.hyrrapp.modules.resumeintelligence.duplicate.entity.CandidateReconciliationAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CandidateReconciliationAuditRepository extends JpaRepository<CandidateReconciliationAuditEntity, Long> {

    List<CandidateReconciliationAuditEntity> findByCaseIdOrderByCreatedAtDesc(Long caseId);

    List<CandidateReconciliationAuditEntity> findByCanonicalCandidateIdOrderByCreatedAtDesc(Long canonicalCandidateId);

    List<CandidateReconciliationAuditEntity> findByMergedCandidateIdOrderByCreatedAtDesc(Long mergedCandidateId);
}

