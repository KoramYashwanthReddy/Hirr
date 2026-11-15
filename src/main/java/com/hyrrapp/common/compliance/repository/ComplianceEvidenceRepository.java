package com.hyrrapp.common.compliance.repository;

import com.hyrrapp.common.compliance.entity.ComplianceEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceEvidenceRepository extends JpaRepository<ComplianceEvidenceEntity, Long> {
    Optional<ComplianceEvidenceEntity> findByEvidenceId(String evidenceId);
    List<ComplianceEvidenceEntity> findByControlId(String controlId);
    List<ComplianceEvidenceEntity> findByEvidenceType(String evidenceType);
    List<ComplianceEvidenceEntity> findByFreshnessState(String freshnessState);
    List<ComplianceEvidenceEntity> findByOrderByCollectedAtDesc();
    boolean existsByEvidenceId(String evidenceId);
}

