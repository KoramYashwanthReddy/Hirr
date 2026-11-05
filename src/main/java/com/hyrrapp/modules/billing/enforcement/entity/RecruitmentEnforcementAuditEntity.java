package com.hyrrapp.modules.billing.enforcement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "recruitment_enforcement_audits",
        indexes = {
                @Index(name = "idx_enforcement_audit_company", columnList = "company_id"),
                @Index(name = "idx_enforcement_audit_eval_at", columnList = "evaluated_at"),
                @Index(name = "idx_enforcement_audit_corr_id", columnList = "correlation_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentEnforcementAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "masked_user_email", length = 128)
    private String maskedUserEmail;

    @Column(name = "feature_key", nullable = false, length = 100)
    private String featureKey;

    @Column(name = "decision", nullable = false, length = 32)
    private String decision;

    @Column(name = "reason_code", nullable = false, length = 64)
    private String reasonCode;

    @Column(name = "requested_units")
    private Long requestedUnits;

    @Column(name = "remaining_units")
    private Long remainingUnits;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "client_ip", length = 45)
    private String clientIp;

    @Column(name = "evaluated_at", nullable = false, updatable = false)
    private Instant evaluatedAt;

    @PrePersist
    public void onPrePersist() {
        if (evaluatedAt == null) {
            evaluatedAt = Instant.now();
        }
    }
}

