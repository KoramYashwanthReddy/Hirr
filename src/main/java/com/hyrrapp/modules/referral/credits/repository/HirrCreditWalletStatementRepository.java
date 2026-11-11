package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditWalletStatementEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditStatementPeriodType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface HirrCreditWalletStatementRepository extends JpaRepository<HirrCreditWalletStatementEntity, Long> {

    Optional<HirrCreditWalletStatementEntity> findByStatementReference(String statementReference);

    Optional<HirrCreditWalletStatementEntity> findByAccountPositionIdAndPeriodTypeAndPeriodStartAndPeriodEnd(
            Long accountPositionId,
            CreditStatementPeriodType periodType,
            LocalDateTime periodStart,
            LocalDateTime periodEnd
    );

    Page<HirrCreditWalletStatementEntity> findByAccountPositionIdOrderByPeriodEndDesc(Long accountPositionId, Pageable pageable);

    Page<HirrCreditWalletStatementEntity> findByCompanyIdOrderByPeriodEndDesc(Long companyId, Pageable pageable);

    Page<HirrCreditWalletStatementEntity> findByOwnerUserIdOrderByPeriodEndDesc(Long ownerUserId, Pageable pageable);
}

