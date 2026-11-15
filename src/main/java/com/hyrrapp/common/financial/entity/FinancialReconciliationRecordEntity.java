package com.hyrrapp.common.financial.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_financial_reconciliation_records")
public class FinancialReconciliationRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "record_id", nullable = false, unique = true, length = 64)
    private String recordId;

    @Column(name = "run_reference", nullable = false, length = 64)
    private String runReference;

    @Column(name = "transaction_reference", length = 64)
    private String transactionReference;

    @Column(name = "provider_transaction_id", length = 128)
    private String providerTransactionId;

    @Column(name = "internal_amount", precision = 14, scale = 4)
    private BigDecimal internalAmount;

    @Column(name = "provider_amount", precision = 14, scale = 4)
    private BigDecimal providerAmount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "outcome", nullable = false, length = 64)
    @Builder.Default
    private String outcome = "MATCHED";

    @Column(name = "discrepancy_details", columnDefinition = "TEXT")
    private String discrepancyDetails;

    @Column(name = "resolution_status", nullable = false, length = 32)
    @Builder.Default
    private String resolutionStatus = "OPEN";

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "resolved_by", length = 128)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

