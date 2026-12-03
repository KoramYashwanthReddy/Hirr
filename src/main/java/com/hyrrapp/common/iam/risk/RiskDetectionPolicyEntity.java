package com.hyrrapp.common.iam.risk;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.risk.AccessRiskModels.*;

@Entity
@Table(name = "iam_risk_detection_policies")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskDetectionPolicyEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "policy_code", nullable = false, unique = true, length = 64) private String policyCode;
    @Enumerated(EnumType.STRING) @Column(name = "risk_category", nullable = false, length = 36) private RiskCategory riskCategory;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private RiskSeverity severity;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private RiskScopeType scopeType;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "inactivity_days") private Integer inactivityDays;
    @Column(name = "max_roles_threshold") private Integer maxRolesThreshold;
    @Column(name = "exclude_service_accounts", nullable = false) @Builder.Default private boolean excludeServiceAccounts = true;
    @Column(name = "require_independent_approval", nullable = false) @Builder.Default private boolean requireIndependentApproval = true;
    @Column(name = "auto_remediation_enabled", nullable = false) @Builder.Default private boolean autoRemediationEnabled = false;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) @Builder.Default private PolicyStatus status = PolicyStatus.ACTIVE;
    @Column(name = "created_by", nullable = false) private Long createdBy;
    @Column(name = "approved_by") private Long approvedBy;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
