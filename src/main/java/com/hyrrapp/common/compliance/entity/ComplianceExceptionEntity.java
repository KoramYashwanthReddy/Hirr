package com.hyrrapp.common.compliance.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_compliance_exceptions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceExceptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "exception_id", length = 60, nullable = false, unique = true)
    private String exceptionId;

    @Column(name = "gap_id", length = 60)
    private String gapId;

    @Column(name = "control_id", length = 60, nullable = false)
    private String controlId;

    @Column(name = "reason", columnDefinition = "TEXT", nullable = false)
    private String reason;

    @Column(name = "compensating_controls", columnDefinition = "TEXT", nullable = false)
    private String compensatingControls;

    @Column(name = "residual_risk", length = 40, nullable = false)
    @Builder.Default
    private String residualRisk = "LOW";

    @Column(name = "approved_by", length = 100, nullable = false)
    private String approvedBy;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

