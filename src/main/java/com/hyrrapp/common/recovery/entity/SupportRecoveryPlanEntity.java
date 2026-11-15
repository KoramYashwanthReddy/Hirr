package com.hyrrapp.common.recovery.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_recovery_plans")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportRecoveryPlanEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plan_id", nullable = false, unique = true, length = 64)
    private String planId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "incident_reference", length = 128)
    private String incidentReference;

    @Column(name = "target_environment", nullable = false, length = 64)
    private String targetEnvironment;

    @Column(name = "selected_recovery_point", length = 64)
    private String selectedRecoveryPoint;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "initiated_by", nullable = false, length = 128)
    private String initiatedBy;

    @Column(name = "approved_by", length = 128)
    private String approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "execution_steps_json", columnDefinition = "TEXT")
    private String executionStepsJson;

    @Column(name = "post_validation_checks_json", columnDefinition = "TEXT")
    private String postValidationChecksJson;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
        if (status == null) status = "DRAFT";
        if (targetEnvironment == null) targetEnvironment = "ISOLATED_SANDBOX";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

