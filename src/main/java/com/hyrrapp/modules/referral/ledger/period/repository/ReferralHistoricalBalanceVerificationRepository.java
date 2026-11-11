package com.hyrrapp.modules.referral.ledger.period.repository;

import com.hyrrapp.modules.referral.ledger.period.entity.ReferralHistoricalBalanceVerificationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralHistoricalBalanceVerificationRepository extends JpaRepository<ReferralHistoricalBalanceVerificationEntity, Long> {

    Optional<ReferralHistoricalBalanceVerificationEntity> findByVerificationReference(String verificationReference);

    List<ReferralHistoricalBalanceVerificationEntity> findByFinancialPeriodIdOrderByVerifiedAtDesc(Long financialPeriodId);

    Page<ReferralHistoricalBalanceVerificationEntity> findByFinancialPeriodId(Long financialPeriodId, Pageable pageable);
}

