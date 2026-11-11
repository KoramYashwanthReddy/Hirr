package com.hyrrapp.modules.referral.dispute.entity;

import com.hyrrapp.modules.referral.dispute.enums.DisputeAuditAction;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_dispute_audits",
        indexes = {
                @Index(name = "idx_ref_disp_audit_dispute", columnList = "dispute_id"),
                @Index(name = "idx_ref_disp_audit_created", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralDisputeAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dispute_id", nullable = false)
    private Long disputeId;

    @Column(name = "dispute_reference", nullable = false, length = 64)
    private String disputeReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 64)
    private DisputeAuditAction action;

    @Column(name = "previous_state", length = 64)
    private String previousState;

    @Column(name = "new_state", length = 64)
    private String newState;

    @Column(name = "operator_user_id", nullable = false)
    private Long operatorUserId;

    @Column(name = "operator_role", length = 64)
    private String operatorRole;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "related_reference", length = 64)
    private String relatedReference;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

