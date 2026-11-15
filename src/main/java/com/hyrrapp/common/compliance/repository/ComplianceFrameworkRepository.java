package com.hyrrapp.common.compliance.repository;

import com.hyrrapp.common.compliance.entity.ComplianceFrameworkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceFrameworkRepository extends JpaRepository<ComplianceFrameworkEntity, Long> {
    Optional<ComplianceFrameworkEntity> findByFrameworkId(String frameworkId);
    List<ComplianceFrameworkEntity> findByStatus(String status);
    List<ComplianceFrameworkEntity> findByIsApplicable(Boolean isApplicable);
    boolean existsByFrameworkId(String frameworkId);
}

