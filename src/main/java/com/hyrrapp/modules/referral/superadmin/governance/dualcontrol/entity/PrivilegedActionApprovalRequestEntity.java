package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionScope;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * JPA entity representing a dual-control privileged action approval request (Module 90).
 */
@Entity
@Table(
        name = "privileged_action_approval_requests",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_priv_act_req_ref", columnNames = {"request_reference"})
        },
        indexes = {
                @Index(name = "idx_priv_approval_status", columnList = "status, created_at DESC"),
                @Index(name = "idx_priv_approval_comp_status", columnList = "company_id, status, created_at DESC"),
                @Index(name = "idx_priv_approval_requester", columnList = "requester_user_id, status"),
                @Index(name = "idx_priv_approval_action", columnList = "action_type, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivilegedActionApprovalRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_reference", nullable = false, length = 64)
    private String requestReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 64)
    private PrivilegedActionType actionType;

    @Column(name = "action_category", nullable = false, length = 64)
    private String actionCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 32)
    @Builder.Default
    private PrivilegedActionScope scope = PrivilegedActionScope.GLOBAL;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "target_entity_type", nullable = false, length = 64)
    private String targetEntityType;

    @Column(name = "target_entity_id", nullable = false, length = 128)
    private String targetEntityId;

    @Column(name = "target_entity_reference", length = 128)
    private String targetEntityReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ApprovalRequestStatus status = ApprovalRequestStatus.PENDING_APPROVAL;

    @Column(name = "requester_user_id", nullable = false)
    private Long requesterUserId;

    @Column(name = "requester_email", nullable = false, length = 255)
    private String requesterEmail;

    @Column(name = "requester_role", nullable = false, length = 64)
    private String requesterRole;

    @Column(name = "request_reason", nullable = false, columnDefinition = "TEXT")
    private String requestReason;

    @Column(name = "proposed_payload_json", columnDefinition = "TEXT")
    private String proposedPayloadJson;

    @Column(name = "payload_fingerprint_sha256", nullable = false, length = 64)
    private String payloadFingerprintSha256;

    @Column(name = "approver_user_id")
    private Long approverUserId;

    @Column(name = "approver_email", length = 255)
    private String approverEmail;

    @Column(name = "approver_role", length = 64)
    private String approverRole;

    @Column(name = "decision_reason", columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "executed_by_user_id")
    private Long executedByUserId;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @Column(name = "execution_result_summary", columnDefinition = "TEXT")
    private String executionResultSummary;

    @Column(name = "execution_error_code", length = 64)
    private String executionErrorCode;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isExpired() {
        return expiresAt != null && LocalDateTime.now().isAfter(expiresAt);
    }
}

