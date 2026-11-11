package com.hyrrapp.modules.referral.consent.entity;

import com.hyrrapp.modules.referral.consent.model.EvidenceAccessType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_evidence_access_audits",
        indexes = {
                @Index(name = "idx_ref_evid_audit_evid", columnList = "evidence_id"),
                @Index(name = "idx_ref_evid_audit_actor", columnList = "actor_user_id"),
                @Index(name = "idx_ref_evid_audit_comp", columnList = "company_id"),
                @Index(name = "idx_ref_evid_audit_created", columnList = "accessed_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralEvidenceAccessAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", nullable = false)
    private Long evidenceId;

    @Column(name = "actor_user_id", nullable = false)
    private Long actorUserId;

    @Column(name = "actor_role", nullable = false, length = 64)
    private String actorRole;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "access_type", nullable = false, length = 64)
    private EvidenceAccessType accessType;

    @Column(name = "access_reason", length = 500)
    private String accessReason;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @CreationTimestamp
    @Column(name = "accessed_at", nullable = false, updatable = false)
    private LocalDateTime accessedAt;
}

