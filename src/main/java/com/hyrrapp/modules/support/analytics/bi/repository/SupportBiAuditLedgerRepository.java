package com.hyrrapp.modules.support.analytics.bi.repository;

import com.hyrrapp.modules.support.analytics.bi.entity.SupportBiAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportBiAuditLedgerRepository extends JpaRepository<SupportBiAuditLedgerEntity, Long> {
    List<SupportBiAuditLedgerEntity> findByCompanyScopeOrderByCreatedAtDesc(String companyScope);
}

