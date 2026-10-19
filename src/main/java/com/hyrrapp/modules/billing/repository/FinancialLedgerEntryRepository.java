package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.FinancialLedgerAccountCategory;
import com.hyrrapp.modules.billing.entity.FinancialLedgerEntryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialLedgerEntryRepository extends JpaRepository<FinancialLedgerEntryEntity, Long> {

    Optional<FinancialLedgerEntryEntity> findByEntryReference(String entryReference);

    Optional<FinancialLedgerEntryEntity> findByIdempotencyKey(String idempotencyKey);

    List<FinancialLedgerEntryEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);

    Page<FinancialLedgerEntryEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId, Pageable pageable);

    List<FinancialLedgerEntryEntity> findBySourceTransactionTypeAndSourceTransactionId(String sourceTransactionType, String sourceTransactionId);

    List<FinancialLedgerEntryEntity> findByPostingGroupId(String postingGroupId);

    @Query("SELECT COALESCE(SUM(e.signedAmount), 0) FROM FinancialLedgerEntryEntity e " +
           "WHERE e.billingAccountId = :accountId AND e.currency = :currency AND e.accountCategory = :category")
    BigDecimal sumSignedAmount(
            @Param("accountId") Long accountId,
            @Param("currency") String currency,
            @Param("category") FinancialLedgerAccountCategory category
    );
}
