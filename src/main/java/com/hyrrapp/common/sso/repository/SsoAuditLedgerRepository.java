package com.hyrrapp.common.sso.repository;

import com.hyrrapp.common.sso.entity.SsoAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SsoAuditLedgerRepository extends JpaRepository<SsoAuditLedgerEntity, Long> {
    List<SsoAuditLedgerEntity> findAllByOrderByCreatedAtDesc();
    List<SsoAuditLedgerEntity> findAllByCompanyIdOrderByCreatedAtDesc(Long companyId);
    List<SsoAuditLedgerEntity> findAllByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, String entityId);
}

