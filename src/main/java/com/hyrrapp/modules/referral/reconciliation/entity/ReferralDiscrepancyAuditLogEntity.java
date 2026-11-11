package com.hyrrapp.modules.referral.reconciliation.entity;

import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyInvestigationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_discrepancy_audit_logs",
        indexes = {
                @Index(name = "idx_rdal_discrepancy", columnList = "discrepancy_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralDiscrepancyAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "discrepancy_id", nullable = false)
    private ReferralBudgetDiscrepancyEntity discrepancy;

    @Column(name = "action", nullable = false, length = 64)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 32)
    private DiscrepancyInvestigationStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 32)
    private DiscrepancyInvestigationStatus newStatus;

    @Column(name = "performed_by_user_id")
    private Long performedByUserId;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

