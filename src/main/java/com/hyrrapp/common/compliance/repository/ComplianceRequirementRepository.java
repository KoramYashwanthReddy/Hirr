package com.hyrrapp.common.compliance.repository;

import com.hyrrapp.common.compliance.entity.ComplianceRequirementEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceRequirementRepository extends JpaRepository<ComplianceRequirementEntity, Long> {
    Optional<ComplianceRequirementEntity> findByRequirementId(String requirementId);
    List<ComplianceRequirementEntity> findByFrameworkId(String frameworkId);
    boolean existsByRequirementId(String requirementId);
}

