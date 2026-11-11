package com.hyrrapp.modules.referral.ledger.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_ledger_audit_logs",
        indexes = {
                @Index(name = "idx_ref_ledger_audit_comp", columnList = "company_id"),
                @Index(name = "idx_ref_ledger_audit_event", columnList = "event_type"),
                @Index(name = "idx_ref_ledger_audit_ref", columnList = "target_reference"),
                @Index(name = "idx_ref_ledger_audit_time", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralLedgerAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "target_type", nullable = false, length = 64)
    private String targetType;

    @Column(name = "target_reference", nullable = false, length = 128)
    private String targetReference;

    @Column(name = "journal_id")
    private Long journalId;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

