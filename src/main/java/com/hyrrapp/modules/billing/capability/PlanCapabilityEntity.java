package com.hyrrapp.modules.billing.capability;

import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_plan_capabilities",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_plan_cap_version_feature", columnNames = {"plan_version_id", "feature_code"})
        },
        indexes = {
                @Index(name = "idx_plan_cap_plan_version", columnList = "plan_version_id, status"),
                @Index(name = "idx_plan_cap_plan", columnList = "plan_id, status"),
                @Index(name = "idx_plan_cap_feature_code", columnList = "feature_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanCapabilityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "plan_version_id")
    private Long planVersionId;

    @Column(name = "feature_code", nullable = false, length = 100)
    private String featureCode;

    @Column(name = "feature_name", length = 150)
    private String featureName;

    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", nullable = false, length = 30)
    @Builder.Default
    private EntitlementValueType valueType = EntitlementValueType.BOOLEAN;

    @Column(name = "boolean_value")
    private Boolean booleanValue;

    @Column(name = "numeric_limit")
    private Long numericLimit;

    @Column(name = "is_unlimited", nullable = false)
    @Builder.Default
    private Boolean isUnlimited = false;

    @Column(name = "config_json", columnDefinition = "TEXT")
    private String configJson;

    @Column(name = "is_included", nullable = false)
    @Builder.Default
    private Boolean isIncluded = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private PlanCapabilityStatus status = PlanCapabilityStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    public void onPrePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (isIncluded == null) isIncluded = true;
        if (status == null) status = PlanCapabilityStatus.ACTIVE;
        if (valueType == null) valueType = EntitlementValueType.BOOLEAN;
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
