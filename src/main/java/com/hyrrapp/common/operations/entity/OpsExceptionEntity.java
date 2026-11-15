package com.hyrrapp.common.operations.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ops_exceptions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsExceptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "exception_id", nullable = false, unique = true, length = 64)
    private String exceptionId;

    @Column(name = "assessment_id", nullable = false, length = 64)
    private String assessmentId;

    @Column(name = "item_id", nullable = false, length = 64)
    private String itemId;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "compensating_controls", nullable = false, columnDefinition = "TEXT")
    private String compensatingControls;

    @Column(name = "residual_risk", nullable = false, length = 32)
    private String residualRisk; // LOW, MEDIUM, HIGH

    @Column(name = "approved_by", nullable = false, length = 255)
    private String approvedBy;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // APPROVED, EXPIRED, REVOKED

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (status == null) status = "APPROVED";
        if (residualRisk == null) residualRisk = "LOW";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }
}

