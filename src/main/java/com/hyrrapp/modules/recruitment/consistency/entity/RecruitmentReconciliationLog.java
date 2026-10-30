package com.hyrrapp.modules.recruitment.consistency.entity;

import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationStatus;
import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Durable persistence entity tracking distributed reconciliation findings and recovery actions (Module 31).
 */
@Entity
@Table(
        name = "recruitment_reconciliation_logs",
        indexes = {
                @Index(name = "idx_rrl_company_type", columnList = "company_id, reconciliation_type"),
                @Index(name = "idx_rrl_status_time", columnList = "status, reconciled_at"),
                @Index(name = "idx_rrl_entity", columnList = "entity_type, entity_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentReconciliationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "reconciliation_type", nullable = false, length = 100)
    private ReconciliationType reconciliationType;

    @Column(name = "entity_type", nullable = false, length = 100)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    private ReconciliationStatus status;

    @Column(name = "discrepancy_details", columnDefinition = "TEXT")
    private String discrepancyDetails;

    @Column(name = "action_taken", length = 100)
    private String actionTaken;

    @Column(name = "operator", length = 150)
    private String operator;

    @Column(name = "reconciled_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime reconciledAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.reconciledAt == null) {
            this.reconciledAt = LocalDateTime.now();
        }
    }
}

