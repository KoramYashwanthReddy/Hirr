package com.hyrrapp.common.financial.repository;

import com.hyrrapp.common.financial.entity.FinancialAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialAuditLedgerRepository extends JpaRepository<FinancialAuditLedgerEntity, Long> {

    Optional<FinancialAuditLedgerEntity> findByEventId(String eventId);

    List<FinancialAuditLedgerEntity> findByTransactionReferenceOrderByCreatedAtDesc(String transactionReference);

    List<FinancialAuditLedgerEntity> findAllByOrderByCreatedAtDesc();
}

