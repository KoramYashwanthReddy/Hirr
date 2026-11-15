package com.hyrrapp.common.compliance.repository;

import com.hyrrapp.common.compliance.entity.ComplianceGapEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceGapRepository extends JpaRepository<ComplianceGapEntity, Long> {
    Optional<ComplianceGapEntity> findByGapId(String gapId);
    List<ComplianceGapEntity> findByControlId(String controlId);
    List<ComplianceGapEntity> findByStatus(String status);
    List<ComplianceGapEntity> findBySeverity(String severity);
    List<ComplianceGapEntity> findByOrderByCreatedAtDesc();
    boolean existsByGapId(String gapId);
}

