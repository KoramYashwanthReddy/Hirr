package com.hyrrapp.modules.referral.ledger.reconciliation.repository;

import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerReconciliationRunEntity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationRunStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;

@Repository
public interface ReferralLedgerReconciliationRunRepository extends JpaRepository<ReferralLedgerReconciliationRunEntity, Long> {

    Optional<ReferralLedgerReconciliationRunEntity> findByRunReference(String runReference);

    Optional<ReferralLedgerReconciliationRunEntity> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    boolean existsByCompanyIdAndStatusIn(Long companyId, Collection<LedgerReconciliationRunStatus> statuses);

    boolean existsByScopeAndStatusIn(com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationScope scope, Collection<LedgerReconciliationRunStatus> statuses);

    @Query("SELECT r FROM ReferralLedgerReconciliationRunEntity r WHERE " +
            "(:companyId IS NULL OR r.companyId = :companyId) AND " +
            "(:status IS NULL OR r.status = :status)")
    Page<ReferralLedgerReconciliationRunEntity> searchRuns(
            @Param("companyId") Long companyId,
            @Param("status") LedgerReconciliationRunStatus status,
            Pageable pageable
    );
}

