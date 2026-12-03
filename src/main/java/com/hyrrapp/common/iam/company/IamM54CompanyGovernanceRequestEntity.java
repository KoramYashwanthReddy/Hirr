package com.hyrrapp.common.iam.company;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.company.IamCompanyModels.CompanyRequestKind;
import static com.hyrrapp.common.iam.company.IamCompanyModels.CompanyRequestStatus;

@Entity
@Table(name = "iam_m54_company_governance_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamM54CompanyGovernanceRequestEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_code", nullable = false, unique = true, length = 64)
    private String requestCode;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_kind", nullable = false, length = 32)
    private CompanyRequestKind requestKind;

    @Column(name = "target_identifier", nullable = false, length = 180)
    private String targetIdentifier;

    @Column(name = "payload_json", nullable = false, columnDefinition = "TEXT")
    private String payloadJson;

    @Column(name = "impact_summary", nullable = false, length = 1000)
    private String impactSummary;

    @Column(name = "justification", nullable = false, length = 500)
    private String justification;

    @Column(name = "requested_state", nullable = false, length = 24)
    private String requestedState;

    @Column(name = "approved_state", nullable = false, length = 24)
    private String approvedState;

    @Column(name = "execution_state", nullable = false, length = 32)
    private String executionState;

    @Column(name = "effective_state", nullable = false, length = 24)
    private String effectiveState;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private CompanyRequestStatus status;

    @Column(name = "requester_id", nullable = false)
    private Long requesterId;

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "executor_id")
    private Long executorId;

    @Column(name = "decision_reason", length = 500)
    private String decisionReason;

    @Column(name = "execution_blocker_reason", length = 500)
    private String executionBlockerReason;

    @Column(name = "correlation_id", nullable = false, length = 120)
    private String correlationId;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "executed_at")
    private Instant executedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @PrePersist
    void onCreate() {
        if (requestedAt == null) requestedAt = Instant.now();
    }
}
