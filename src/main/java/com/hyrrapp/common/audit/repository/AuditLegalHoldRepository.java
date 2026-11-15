package com.hyrrapp.common.audit.repository;

import com.hyrrapp.common.audit.entity.AuditLegalHoldEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuditLegalHoldRepository extends JpaRepository<AuditLegalHoldEntity, Long> {

    Optional<AuditLegalHoldEntity> findByHoldId(String holdId);

    List<AuditLegalHoldEntity> findByStatus(String status);

    List<AuditLegalHoldEntity> findByStatusAndCompanyId(String status, Long companyId);

    List<AuditLegalHoldEntity> findByStatusAndTargetScopeTypeAndTargetScopeId(String status, String targetScopeType, String targetScopeId);

    boolean existsByStatusAndTargetScopeTypeAndTargetScopeId(String status, String targetScopeType, String targetScopeId);

    boolean existsByStatusAndCompanyScope(String status, String companyScope);

    List<AuditLegalHoldEntity> findAllByOrderByCreatedAtDesc();
}

