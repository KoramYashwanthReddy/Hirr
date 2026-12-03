package com.hyrrapp.common.iam.sod;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.sod.SodModels.*;

@Entity
@Table(name = "iam_sod_rules")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SodRuleEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "rule_code", nullable = false, unique = true, length = 64) private String ruleCode;
    @Enumerated(EnumType.STRING) @Column(name = "rule_type", nullable = false, length = 32) private SodRuleType ruleType;
    @Column(name = "subject_a", nullable = false, length = 180) private String subjectA;
    @Column(name = "subject_b", nullable = false, length = 180) private String subjectB;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private SodScopeType scopeType;
    @Column(name = "tenant_id") private Long tenantId;
    @Enumerated(EnumType.STRING) @Column(name = "enforcement_mode", nullable = false, length = 20) @Builder.Default private EnforcementMode enforcementMode = EnforcementMode.BLOCK;
    @Column(name = "policy_version", nullable = false, length = 40) private String policyVersion;
    @Column(name = "approval_reference", nullable = false, length = 160) private String approvalReference;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) @Builder.Default private SodRuleStatus status = SodRuleStatus.ACTIVE;
    @Column(name = "created_by", nullable = false) private Long createdBy;
    @Column(name = "approved_by") private Long approvedBy;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
