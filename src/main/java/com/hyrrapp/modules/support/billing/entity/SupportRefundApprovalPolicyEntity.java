package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "support_refund_approval_policies", indexes = {
        @Index(name = "idx_srap_policy_code", columnList = "policy_code", unique = true),
        @Index(name = "idx_srap_active", columnList = "active")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportRefundApprovalPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, unique = true, length = 100)
    private String policyCode;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "min_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal minAmount = BigDecimal.ZERO;

    @Column(name = "max_amount", precision = 12, scale = 2)
    private BigDecimal maxAmount;

    @Column(name = "required_approval_levels", nullable = false)
    @Builder.Default
    private Integer requiredApprovalLevels = 1;

    @Column(name = "required_role", nullable = false, length = 100)
    private String requiredRole;

    @Column(name = "separation_of_duties_enforced", nullable = false)
    @Builder.Default
    private Boolean separationOfDutiesEnforced = true;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
