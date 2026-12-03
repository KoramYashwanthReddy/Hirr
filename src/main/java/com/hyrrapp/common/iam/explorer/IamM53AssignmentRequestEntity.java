package com.hyrrapp.common.iam.explorer;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.explorer.IamExplorerModels.AssignmentRequestKind;
import static com.hyrrapp.common.iam.explorer.IamExplorerModels.AssignmentRequestStatus;

@Entity
@Table(name = "iam_m53_assignment_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamM53AssignmentRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_code", nullable = false, unique = true, length = 64)
    private String requestCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_kind", nullable = false, length = 32)
    private AssignmentRequestKind requestKind;

    @Column(name = "target_principal_id", nullable = false)
    private Long targetPrincipalId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "scope_type", nullable = false, length = 16)
    private String scopeType;

    @Column(name = "resource_scope", length = 160)
    private String resourceScope;

    @Column(name = "target_role_or_permission", nullable = false, length = 180)
    private String targetRoleOrPermission;

    @Column(name = "payload_json", nullable = false, columnDefinition = "TEXT")
    private String payloadJson;

    @Column(name = "impact_summary", nullable = false, length = 1000)
    private String impactSummary;

    @Column(name = "sod_warnings_json", nullable = false, columnDefinition = "TEXT")
    private String sodWarningsJson;

    @Column(name = "grant_boundary_status", nullable = false, length = 40)
    private String grantBoundaryStatus;

    @Column(name = "justification", nullable = false, length = 500)
    private String justification;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "requested_state", nullable = false, length = 24)
    private String requestedState;

    @Column(name = "approved_state", nullable = false, length = 24)
    private String approvedState;

    @Column(name = "provisioning_state", nullable = false, length = 32)
    private String provisioningState;

    @Column(name = "effective_state", nullable = false, length = 24)
    private String effectiveState;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AssignmentRequestStatus status;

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
        if (requestedAt == null) {
            requestedAt = Instant.now();
        }
    }
}
