package com.hyrrapp.common.iam.compliance;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.*;

@Entity
@Table(name = "iam_compliance_controls")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceControlEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "control_code", nullable = false, length = 64) private String controlCode;
    @Enumerated(EnumType.STRING) @Column(name = "framework_code", nullable = false, length = 32) private FrameworkCode frameworkCode;
    @Column(name = "framework_version", nullable = false, length = 32) private String frameworkVersion;
    @Column(name = "requirement_ref", nullable = false, length = 80) private String requirementRef;
    @Column(nullable = false, length = 180) private String title;
    @Column(nullable = false, columnDefinition = "TEXT") private String description;
    @Column(name = "control_domain", nullable = false, length = 64) private String controlDomain;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private ComplianceScopeType scopeType;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "policy_id") private Long policyId;
    @Column(name = "owner_id", nullable = false) private Long ownerId;
    @Enumerated(EnumType.STRING) @Column(name = "implementation_state", nullable = false, length = 24) @Builder.Default private ImplementationState implementationState = ImplementationState.CONFIGURED;
    @Enumerated(EnumType.STRING) @Column(name = "effectiveness_status", nullable = false, length = 24) @Builder.Default private EffectivenessStatus effectivenessStatus = EffectivenessStatus.NOT_ASSESSED;
    @Column(name = "review_due_at") private Instant reviewDueAt;
    @Column(name = "last_assessed_at") private Instant lastAssessedAt;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
