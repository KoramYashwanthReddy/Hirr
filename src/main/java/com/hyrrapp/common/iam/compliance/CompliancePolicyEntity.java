package com.hyrrapp.common.iam.compliance;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.*;

@Entity
@Table(name = "iam_compliance_policies")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompliancePolicyEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "policy_code", nullable = false, length = 64) private String policyCode;
    @Column(nullable = false, length = 180) private String title;
    @Column(name = "policy_version", nullable = false, length = 32) private String policyVersion;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private ComplianceScopeType scopeType;
    @Column(name = "tenant_id") private Long tenantId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) @Builder.Default private PolicyStatus status = PolicyStatus.DRAFT;
    @Column(name = "retention_days") private Integer retentionDays;
    @Column(name = "review_frequency_days") private Integer reviewFrequencyDays;
    @Column(name = "owner_id", nullable = false) private Long ownerId;
    @Column(name = "approved_by") private Long approvedBy;
    @Column(name = "approved_at") private Instant approvedAt;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
