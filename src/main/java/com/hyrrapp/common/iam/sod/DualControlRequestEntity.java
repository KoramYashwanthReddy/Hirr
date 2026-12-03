package com.hyrrapp.common.iam.sod;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.sod.SodModels.*;

@Entity
@Table(name = "iam_dual_control_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DualControlRequestEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "action_code", nullable = false, length = 80) private String actionCode;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ActionClassification classification;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private SodScopeType scopeType;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "resource_type", length = 64) private String resourceType;
    @Column(name = "resource_id", length = 120) private String resourceId;
    @Column(name = "maker_id", nullable = false) private Long makerId;
    @Column(name = "maker_person_key", nullable = false, length = 160) private String makerPersonKey;
    @Column(name = "target_principal_id") private Long targetPrincipalId;
    @Column(name = "target_person_key", length = 160) private String targetPersonKey;
    @Column(name = "issuer_id") private Long issuerId;
    @Column(name = "parameters_json", nullable = false, columnDefinition = "TEXT") private String parametersJson;
    @Column(name = "intent_digest", nullable = false, length = 128) private String intentDigest;
    @Column(name = "policy_version", nullable = false, length = 40) private String policyVersion;
    @Column(name = "required_approvals", nullable = false) private int requiredApprovals;
    @Column(name = "requires_security_governance", nullable = false) private boolean requiresSecurityGovernance;
    @Column(name = "security_governance_approved", nullable = false) @Builder.Default private boolean securityGovernanceApproved = false;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private DualControlStatus status;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "executed_at") private Instant executedAt;
    @Column(name = "execution_result", length = 500) private String executionResult;
    @Column(name = "idempotency_key", length = 120) private String idempotencyKey;
    @Column(name = "security_revision", nullable = false) @Builder.Default private long securityRevision = 0L;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
