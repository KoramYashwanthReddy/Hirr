package com.hyrrapp.modules.referral.tax.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_tax_audit_logs",
        indexes = {
                @Index(name = "idx_ref_tax_audit_comp", columnList = "company_id"),
                @Index(name = "idx_ref_tax_audit_event", columnList = "event_type"),
                @Index(name = "idx_ref_tax_audit_ref", columnList = "target_reference"),
                @Index(name = "idx_ref_tax_audit_time", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralTaxAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "target_type", nullable = false, length = 64)
    private String targetType;

    @Column(name = "target_reference", nullable = false, length = 64)
    private String targetReference;

    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "policy_version")
    private Integer policyVersion;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
