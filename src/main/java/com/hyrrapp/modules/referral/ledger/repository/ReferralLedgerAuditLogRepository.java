package com.hyrrapp.modules.referral.ledger.repository;

import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralLedgerAuditLogRepository extends JpaRepository<ReferralLedgerAuditLogEntity, Long> {

    List<ReferralLedgerAuditLogEntity> findByJournalIdOrderByCreatedAtDesc(Long journalId);

    Page<ReferralLedgerAuditLogEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);
}

