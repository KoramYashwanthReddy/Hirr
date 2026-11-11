package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditLedgerTransactionRepository extends
        JpaRepository<HirrCreditLedgerTransactionEntity, Long>,
        JpaSpecificationExecutor<HirrCreditLedgerTransactionEntity> {

    Optional<HirrCreditLedgerTransactionEntity> findByTransactionReference(String transactionReference);

    Optional<HirrCreditLedgerTransactionEntity> findByIdempotencyKey(String idempotencyKey);

    List<HirrCreditLedgerTransactionEntity> findByAccountPositionIdOrderByCreatedAtDesc(Long accountPositionId);

    long countByAccountPositionId(Long accountPositionId);

    Page<HirrCreditLedgerTransactionEntity> findByAccountPositionIdOrderByCreatedAtDesc(Long accountPositionId, Pageable pageable);

    Page<HirrCreditLedgerTransactionEntity> findByAccountPositionIdAndTransactionTypeOrderByCreatedAtDesc(
            Long accountPositionId,
            HirrCreditTransactionType transactionType,
            Pageable pageable
    );

    Page<HirrCreditLedgerTransactionEntity> findByAccountPositionIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            Long accountPositionId,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable
    );

    Page<HirrCreditLedgerTransactionEntity> findByAccountPositionIdAndTransactionTypeAndCreatedAtBetweenOrderByCreatedAtDesc(
            Long accountPositionId,
            HirrCreditTransactionType transactionType,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable
    );

    List<HirrCreditLedgerTransactionEntity> findByRelatedTransactionReferenceOrderByCreatedAtAsc(String relatedTransactionReference);

    List<HirrCreditLedgerTransactionEntity> findByCompensatedTransactionIdOrderByCreatedAtAsc(Long compensatedTransactionId);

    List<HirrCreditLedgerTransactionEntity> findByCreditAwardIdOrderByCreatedAtAsc(Long creditAwardId);

    List<HirrCreditLedgerTransactionEntity> findByReferralSubmissionId(Long referralSubmissionId);

    List<HirrCreditLedgerTransactionEntity> findByOwnerUserIdOrderByCreatedAtDesc(Long ownerUserId);

    long countByOwnerUserId(Long ownerUserId);

    List<HirrCreditLedgerTransactionEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    @Query("SELECT COALESCE(SUM(t.creditQuantity), 0) FROM HirrCreditLedgerTransactionEntity t WHERE t.transactionType = :transactionType")
    BigDecimal sumQuantityByTransactionType(@Param("transactionType") HirrCreditTransactionType transactionType);

    @Query("SELECT COALESCE(SUM(t.creditQuantity), 0) FROM HirrCreditLedgerTransactionEntity t WHERE t.transactionType = :transactionType AND t.createdAt >= :start AND t.createdAt <= :end")
    BigDecimal sumQuantityByTransactionTypeAndCreatedAtBetween(@Param("transactionType") HirrCreditTransactionType transactionType, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT t.transactionType, COALESCE(SUM(t.creditQuantity), 0), COUNT(t) FROM HirrCreditLedgerTransactionEntity t GROUP BY t.transactionType")
    List<Object[]> sumQuantityAndCountGroupedByTransactionType();

    @Query("SELECT t.transactionType, COALESCE(SUM(t.creditQuantity), 0), COUNT(t) FROM HirrCreditLedgerTransactionEntity t WHERE t.createdAt >= :start AND t.createdAt <= :end GROUP BY t.transactionType")
    List<Object[]> sumQuantityAndCountGroupedByTransactionTypeAndCreatedAtBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(t.creditQuantity), 0) FROM HirrCreditLedgerTransactionEntity t WHERE t.companyId = :companyId AND t.transactionType = :transactionType")
    BigDecimal sumQuantityByCompanyIdAndTransactionType(@Param("companyId") Long companyId, @Param("transactionType") HirrCreditTransactionType transactionType);

    @Query("SELECT COALESCE(SUM(t.creditQuantity), 0) FROM HirrCreditLedgerTransactionEntity t WHERE t.companyId = :companyId AND t.transactionType = :transactionType AND t.createdAt >= :start AND t.createdAt <= :end")
    BigDecimal sumQuantityByCompanyIdAndTransactionTypeAndCreatedAtBetween(@Param("companyId") Long companyId, @Param("transactionType") HirrCreditTransactionType transactionType, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(t.signedCreditDelta), 0) FROM HirrCreditLedgerTransactionEntity t WHERE t.accountPositionId = :accountPositionId")
    BigDecimal sumSignedCreditDeltaByAccountPositionId(@Param("accountPositionId") Long accountPositionId);

    Page<HirrCreditLedgerTransactionEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<HirrCreditLedgerTransactionEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    Page<HirrCreditLedgerTransactionEntity> findByTransactionTypeOrderByCreatedAtDesc(HirrCreditTransactionType transactionType, Pageable pageable);
}

