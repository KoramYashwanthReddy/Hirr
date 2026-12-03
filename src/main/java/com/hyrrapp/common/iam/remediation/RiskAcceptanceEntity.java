package com.hyrrapp.common.iam.remediation;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.remediation.RemediationModels.*;

@Entity
@Table(name = "iam_risk_acceptances")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskAcceptanceEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "acceptance_code", nullable = false, unique = true, length = 64) private String acceptanceCode;
    @Column(name = "remediation_case_id") private Long remediationCaseId;
    @Column(name = "exception_id") private Long exceptionId;
    @Column(name = "principal_id", nullable = false) private Long principalId;
    @Column(name = "tenant_id") private Long tenantId;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private GovernanceScopeType scopeType;
    @Enumerated(EnumType.STRING) @Column(name = "residual_risk_level", nullable = false, length = 16) private SeverityLevel residualRiskLevel;
    @Column(name = "business_justification", nullable = false, length = 500) private String businessJustification;
    @Column(name = "compensating_control", nullable = false, length = 500) private String compensatingControl;
    @Column(name = "requested_by", nullable = false) private Long requestedBy;
    @Column(name = "approved_by") private Long approvedBy;
    @Column(name = "approved_at") private Instant approvedAt;
    @Column(name = "review_due_at", nullable = false) private Instant reviewDueAt;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) @Builder.Default private RiskAcceptanceStatus status = RiskAcceptanceStatus.PENDING_APPROVAL;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
