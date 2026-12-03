package com.hyrrapp.common.iam.governance;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.governance.IamGovernanceModels.PolicyRequestKind;
import static com.hyrrapp.common.iam.governance.IamGovernanceModels.PolicyRequestStatus;

@Entity
@Table(name = "iam_m55_policy_change_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamM55PolicyChangeRequestEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_code", nullable = false, unique = true, length = 64)
    private String requestCode;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "scope_type", nullable = false, length = 16)
    private String scopeType;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_kind", nullable = false, length = 32)
    private PolicyRequestKind requestKind;

    @Column(name = "policy_key", nullable = false, length = 120)
    private String policyKey;

    @Column(name = "target_version", nullable = false, length = 64)
    private String targetVersion;

    @Column(name = "conditions_json", nullable = false, columnDefinition = "TEXT")
    private String conditionsJson;

    @Column(name = "impact_summary", nullable = false, length = 1000)
    private String impactSummary;

    @Column(name = "justification", nullable = false, length = 500)
    private String justification;

    @Column(name = "requested_state", nullable = false, length = 24)
    private String requestedState;

    @Column(name = "approved_state", nullable = false, length = 24)
    private String approvedState;

    @Column(name = "published_state", nullable = false, length = 24)
    private String publishedState;

    @Column(name = "effective_state", nullable = false, length = 24)
    private String effectiveState;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PolicyRequestStatus status;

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

    @Column(name = "published_at")
    private Instant publishedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @PrePersist
    void onCreate() {
        if (requestedAt == null) requestedAt = Instant.now();
        if (conditionsJson == null || conditionsJson.isBlank()) conditionsJson = "{}";
    }
}
