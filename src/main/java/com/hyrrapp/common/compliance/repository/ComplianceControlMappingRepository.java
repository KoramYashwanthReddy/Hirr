package com.hyrrapp.common.compliance.repository;

import com.hyrrapp.common.compliance.entity.ComplianceControlMappingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceControlMappingRepository extends JpaRepository<ComplianceControlMappingEntity, Long> {
    Optional<ComplianceControlMappingEntity> findByMappingId(String mappingId);
    List<ComplianceControlMappingEntity> findByRequirementId(String requirementId);
    List<ComplianceControlMappingEntity> findByControlId(String controlId);
}

