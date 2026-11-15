package com.hyrrapp.common.compliance.repository;

import com.hyrrapp.common.compliance.entity.ComplianceExceptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceExceptionRepository extends JpaRepository<ComplianceExceptionEntity, Long> {
    Optional<ComplianceExceptionEntity> findByExceptionId(String exceptionId);
    List<ComplianceExceptionEntity> findByControlId(String controlId);
    List<ComplianceExceptionEntity> findByIsActive(Boolean isActive);
    List<ComplianceExceptionEntity> findByOrderByCreatedAtDesc();
    boolean existsByExceptionId(String exceptionId);
}

