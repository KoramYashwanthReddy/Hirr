package com.hyrrapp.common.compliance.repository;

import com.hyrrapp.common.compliance.entity.ComplianceControlEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceControlRepository extends JpaRepository<ComplianceControlEntity, Long> {
    Optional<ComplianceControlEntity> findByControlId(String controlId);
    List<ComplianceControlEntity> findByStatus(String status);
    List<ComplianceControlEntity> findByComponent(String component);
    boolean existsByControlId(String controlId);
}

