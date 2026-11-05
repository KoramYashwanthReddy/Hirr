package com.hyrrapp.modules.billing.policy.entity;

import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable audit entity tracking company policy override lifecycle and changes (Module 30).
 */
@Entity
@Table(
        name = "company_policy_override_audits",
        indexes = {
                @Index(name = "idx_policy_audit_company", columnList = "company_id"),
                @Index(name = "idx_policy_audit_created", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyPolicyOverrideAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "feature_key", nullable = false, length = 100)
    private String featureKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "policy_category", nullable = false, length = 50)
    private PolicyCategory policyCategory;

    @Column(name = "action", nullable = false, length = 50)
    private String action; // CREATED, UPDATED, DELETED

    @Column(name = "previous_value", columnDefinition = "TEXT")
    private String previousValue;

    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "version")
    private Integer version;

    @Column(name = "actor", nullable = false, length = 150)
    private String actor;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}

