package com.hyrrapp.modules.referral.ledger.reconciliation.repository;

import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerDiscrepancyEntity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyCategory;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancySeverity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralLedgerDiscrepancyRepository extends JpaRepository<ReferralLedgerDiscrepancyEntity, Long> {

    Optional<ReferralLedgerDiscrepancyEntity> findByDiscrepancyReference(String discrepancyReference);

    Optional<ReferralLedgerDiscrepancyEntity> findByFingerprintAndStatusNotIn(String fingerprint, Collection<LedgerDiscrepancyStatus> terminalStatuses);

    List<ReferralLedgerDiscrepancyEntity> findByReconciliationRunId(Long runId);

    List<ReferralLedgerDiscrepancyEntity> findByCompanyIdAndStatus(Long companyId, LedgerDiscrepancyStatus status);

    @Query("SELECT d FROM ReferralLedgerDiscrepancyEntity d WHERE " +
            "(:companyId IS NULL OR d.companyId = :companyId) AND " +
            "(:category IS NULL OR d.category = :category) AND " +
            "(:status IS NULL OR d.status = :status) AND " +
            "(:severity IS NULL OR d.severity = :severity)")
    Page<ReferralLedgerDiscrepancyEntity> searchDiscrepancies(
            @Param("companyId") Long companyId,
            @Param("category") LedgerDiscrepancyCategory category,
            @Param("status") LedgerDiscrepancyStatus status,
            @Param("severity") LedgerDiscrepancySeverity severity,
            Pageable pageable
    );
}

