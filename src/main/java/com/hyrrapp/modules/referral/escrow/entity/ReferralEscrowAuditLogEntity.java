package com.hyrrapp.modules.referral.escrow.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_escrow_audit_logs",
        indexes = {
                @Index(name = "idx_ref_escrow_audit_alloc", columnList = "allocation_id"),
                @Index(name = "idx_ref_escrow_audit_comp", columnList = "company_id"),
                @Index(name = "idx_ref_escrow_audit_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralEscrowAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "allocation_id")
    private Long allocationId;

    @Column(name = "payable_id")
    private Long payableId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "action", nullable = false, length = 64)
    private String action;

    @Column(name = "previous_status", length = 32)
    private String previousStatus;

    @Column(name = "new_status", length = 32)
    private String newStatus;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_type", nullable = false, length = 32)
    @Builder.Default
    private String actorType = "SYSTEM";

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

