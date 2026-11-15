package com.hyrrapp.common.tenant.isolation.repository;

import com.hyrrapp.common.tenant.isolation.entity.TenantSecurityAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TenantSecurityAuditLedgerRepository extends JpaRepository<TenantSecurityAuditLedgerEntity, String> {
    List<TenantSecurityAuditLedgerEntity> findByTargetTenantId(Long targetTenantId);
    List<TenantSecurityAuditLedgerEntity> findByActorEmail(String actorEmail);
    List<TenantSecurityAuditLedgerEntity> findAllByOrderByCreatedAtDesc();
}

