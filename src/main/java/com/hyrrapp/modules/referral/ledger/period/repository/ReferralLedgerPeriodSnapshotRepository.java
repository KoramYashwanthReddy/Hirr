package com.hyrrapp.modules.referral.ledger.period.repository;

import com.hyrrapp.modules.referral.ledger.period.entity.ReferralLedgerPeriodSnapshotEntity;
import com.hyrrapp.modules.referral.ledger.period.enums.LedgerSnapshotStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralLedgerPeriodSnapshotRepository extends JpaRepository<ReferralLedgerPeriodSnapshotEntity, Long> {

    Optional<ReferralLedgerPeriodSnapshotEntity> findBySnapshotReference(String snapshotReference);

    Optional<ReferralLedgerPeriodSnapshotEntity> findByFinancialPeriodIdAndStatus(Long financialPeriodId, LedgerSnapshotStatus status);

    List<ReferralLedgerPeriodSnapshotEntity> findByFinancialPeriodIdOrderBySnapshotVersionDesc(Long financialPeriodId);
}

