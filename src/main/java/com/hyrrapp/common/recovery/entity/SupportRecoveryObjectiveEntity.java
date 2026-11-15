package com.hyrrapp.common.recovery.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_recovery_objectives")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportRecoveryObjectiveEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "objective_id", nullable = false, unique = true, length = 64)
    private String objectiveId;

    @Column(name = "data_category", nullable = false, unique = true, length = 64)
    private String dataCategory;

    @Column(name = "target_rpo_minutes", nullable = false)
    private Integer targetRpoMinutes;

    @Column(name = "target_rto_minutes", nullable = false)
    private Integer targetRtoMinutes;

    @Column(name = "last_verified_recovery_point")
    private OffsetDateTime lastVerifiedRecoveryPoint;

    @Column(name = "last_measured_rto_seconds")
    private Integer lastMeasuredRtoSeconds;

    @Column(name = "rpo_compliance_status", nullable = false, length = 32)
    private String rpoComplianceStatus;

    @Column(name = "rto_compliance_status", nullable = false, length = 32)
    private String rtoComplianceStatus;

    @Column(name = "criticality", nullable = false, length = 32)
    private String criticality;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
        if (targetRpoMinutes == null) targetRpoMinutes = 30;
        if (targetRtoMinutes == null) targetRtoMinutes = 15;
        if (rpoComplianceStatus == null) rpoComplianceStatus = "COMPLIANT";
        if (rtoComplianceStatus == null) rtoComplianceStatus = "COMPLIANT";
        if (criticality == null) criticality = "CRITICAL";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

