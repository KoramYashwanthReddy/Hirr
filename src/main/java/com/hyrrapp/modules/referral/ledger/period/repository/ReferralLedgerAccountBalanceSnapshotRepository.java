package com.hyrrapp.modules.referral.ledger.period.repository;

import com.hyrrapp.modules.referral.ledger.period.entity.ReferralLedgerAccountBalanceSnapshotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralLedgerAccountBalanceSnapshotRepository extends JpaRepository<ReferralLedgerAccountBalanceSnapshotEntity, Long> {

    List<ReferralLedgerAccountBalanceSnapshotEntity> findByPeriodSnapshotIdOrderByAccountCodeAsc(Long periodSnapshotId);
}

