package com.hyrrapp.modules.referral.budget.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "campaign_budget_audit_logs",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cbal_uuid", columnNames = {"audit_uuid"})
        },
        indexes = {
                @Index(name = "idx_cbal_budget", columnList = "budget_id, created_at"),
                @Index(name = "idx_cbal_company", columnList = "company_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignBudgetAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_uuid", nullable = false, length = 64)
    private String auditUuid;

    @Column(name = "budget_id", nullable = false)
    private Long budgetId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "reservation_id")
    private Long reservationId;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "previous_allocated", nullable = false, precision = 16, scale = 2)
    private BigDecimal previousAllocated;

    @Column(name = "new_allocated", nullable = false, precision = 16, scale = 2)
    private BigDecimal newAllocated;

    @Column(name = "previous_reserved", nullable = false, precision = 16, scale = 2)
    private BigDecimal previousReserved;

    @Column(name = "new_reserved", nullable = false, precision = 16, scale = 2)
    private BigDecimal newReserved;

    @Column(name = "previous_consumed", nullable = false, precision = 16, scale = 2)
    private BigDecimal previousConsumed;

    @Column(name = "new_consumed", nullable = false, precision = 16, scale = 2)
    private BigDecimal newConsumed;

    @Column(name = "previous_available", nullable = false, precision = 16, scale = 2)
    private BigDecimal previousAvailable;

    @Column(name = "new_available", nullable = false, precision = 16, scale = 2)
    private BigDecimal newAvailable;

    @Column(name = "delta_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal deltaAmount;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

