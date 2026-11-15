package com.hyrrapp.common.financial.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_financial_reconciliation_runs")
public class FinancialReconciliationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_reference", nullable = false, unique = true, length = 64)
    private String runReference;

    @Column(name = "provider", nullable = false, length = 64)
    @Builder.Default
    private String provider = "RAZORPAY";

    @Column(name = "period_start", nullable = false)
    private Instant periodStart;

    @Column(name = "period_end", nullable = false)
    private Instant periodEnd;

    @Column(name = "total_scanned", nullable = false)
    @Builder.Default
    private Integer totalScanned = 0;

    @Column(name = "matched_count", nullable = false)
    @Builder.Default
    private Integer matchedCount = 0;

    @Column(name = "discrepancy_count", nullable = false)
    @Builder.Default
    private Integer discrepancyCount = 0;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "COMPLETED";

    @Column(name = "triggered_by", nullable = false, length = 128)
    private String triggeredBy;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;
}

