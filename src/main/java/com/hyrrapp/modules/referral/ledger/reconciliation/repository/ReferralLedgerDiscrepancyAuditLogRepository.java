package com.hyrrapp.modules.referral.ledger.reconciliation.repository;

import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerDiscrepancyAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralLedgerDiscrepancyAuditLogRepository extends JpaRepository<ReferralLedgerDiscrepancyAuditLogEntity, Long> {

    List<ReferralLedgerDiscrepancyAuditLogEntity> findByDiscrepancyIdOrderByCreatedAtDesc(Long discrepancyId);
}

