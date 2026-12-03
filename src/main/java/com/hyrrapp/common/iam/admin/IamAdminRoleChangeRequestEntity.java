package com.hyrrapp.common.iam.admin;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.admin.IamAdminModels.RoleChangeRequestStatus;
import static com.hyrrapp.common.iam.admin.IamAdminModels.RoleChangeRequestType;

@Entity
@Table(name = "iam_admin_role_change_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamAdminRoleChangeRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_code", nullable = false, unique = true, length = 64)
    private String requestCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false, length = 32)
    private RoleChangeRequestType requestType;

    @Column(name = "target_role_id")
    private Long targetRoleId;

    @Column(name = "source_role_id")
    private Long sourceRoleId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "scope_type", nullable = false, length = 16)
    private String scopeType;

    @Column(name = "namespace", nullable = false, length = 60)
    private String namespace;

    @Column(name = "role_code", nullable = false, length = 80)
    private String roleCode;

    @Column(name = "classification", nullable = false, length = 80)
    private String classification;

    @Column(name = "owner", nullable = false, length = 160)
    private String owner;

    @Column(name = "provenance", nullable = false, length = 500)
    private String provenance;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "protected_role", nullable = false)
    private boolean protectedRole;

    @Column(name = "target_lifecycle", length = 20)
    private String targetLifecycle;

    @Column(name = "justification", nullable = false, length = 500)
    private String justification;

    @Column(name = "impact_summary", nullable = false, length = 1000)
    private String impactSummary;

    @Column(name = "requested_state", nullable = false, length = 24)
    private String requestedState;

    @Column(name = "approved_state", nullable = false, length = 24)
    private String approvedState;

    @Column(name = "published_state", nullable = false, length = 24)
    private String publishedState;

    @Column(name = "effective_state", nullable = false, length = 24)
    private String effectiveState;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private RoleChangeRequestStatus status;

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

    @Column(name = "expected_role_version")
    private Long expectedRoleVersion;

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
        if (requestedAt == null) {
            requestedAt = Instant.now();
        }
    }
}
