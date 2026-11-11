package com.hyrrapp.modules.referral.budget.entity;

import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "campaign_budget_allocations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cba_reference", columnNames = {"allocation_reference"}),
                @UniqueConstraint(name = "uk_cba_idempotency", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_cba_budget", columnList = "budget_id, created_at"),
                @Index(name = "idx_cba_company_campaign", columnList = "company_id, campaign_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignBudgetAllocationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "allocation_reference", nullable = false, length = 64)
    private String allocationReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    private CampaignReferralBudgetEntity budget;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Enumerated(EnumType.STRING)
    @Column(name = "allocation_type", nullable = false, length = 32)
    private BudgetAllocationType allocationType;

    @Column(name = "amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "previous_allocated_budget", nullable = false, precision = 16, scale = 2)
    private BigDecimal previousAllocatedBudget;

    @Column(name = "new_allocated_budget", nullable = false, precision = 16, scale = 2)
    private BigDecimal newAllocatedBudget;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "allocated_by_user_id")
    private Long allocatedByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

