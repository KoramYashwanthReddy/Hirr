package com.hyrrapp.modules.billing.entitlement;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_entitlement_evaluations",
        indexes = {
                @Index(name = "idx_ent_eval_account_feature", columnList = "billing_account_id, feature_code, created_at DESC"),
                @Index(name = "idx_ent_eval_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EntitlementEvaluationAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "feature_code", nullable = false, length = 100)
    private String featureCode;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "decision", nullable = false, length = 20)
    private String decision; // ALLOWED, DENIED

    @Column(name = "reason_code", nullable = false, length = 50)
    private String reasonCode;

    @Column(name = "effective_value", length = 100)
    private String effectiveValue;

    @Column(name = "current_usage")
    private Long currentUsage;

    @Column(name = "evaluated_limit")
    private Long evaluatedLimit;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
