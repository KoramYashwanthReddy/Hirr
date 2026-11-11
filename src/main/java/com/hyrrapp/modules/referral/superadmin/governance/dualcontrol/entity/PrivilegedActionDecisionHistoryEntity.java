package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Append-only immutable decision history tracking every state transition on an approval request.
 */
@Entity
@Table(
        name = "privileged_action_decision_history",
        indexes = {
                @Index(name = "idx_priv_dec_hist_req", columnList = "approval_request_id, occurred_at ASC"),
                @Index(name = "idx_priv_dec_hist_actor", columnList = "actor_user_id, occurred_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivilegedActionDecisionHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "approval_request_id", nullable = false)
    private Long approvalRequestId;

    @Column(name = "request_reference", nullable = false, length = 64)
    private String requestReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 32)
    private ApprovalRequestStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 32)
    private ApprovalRequestStatus toStatus;

    @Column(name = "actor_user_id", nullable = false)
    private Long actorUserId;

    @Column(name = "actor_email", nullable = false, length = 255)
    private String actorEmail;

    @Column(name = "actor_role", nullable = false, length = 64)
    private String actorRole;

    @Column(name = "decision_notes", columnDefinition = "TEXT")
    private String decisionNotes;

    @CreationTimestamp
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;

    @Column(name = "client_ip", length = 64)
    private String clientIp;

    @Column(name = "user_agent", length = 255)
    private String userAgent;
}

