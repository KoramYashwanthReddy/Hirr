package com.hyrrapp.modules.support.manager.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_manager_alert_thresholds",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_smat_threshold_id", columnNames = {"threshold_id"}),
                @UniqueConstraint(name = "uk_smat_scope", columnNames = {"scope_type", "scope_id"})
        },
        indexes = {
                @Index(name = "idx_smat_threshold_id", columnList = "threshold_id"),
                @Index(name = "idx_smat_scope", columnList = "scope_type, scope_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportManagerAlertThresholdEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "threshold_id", nullable = false, unique = true, length = 64)
    private String thresholdId;

    @Column(name = "scope_type", nullable = false, length = 32)
    private String scopeType;

    @Column(name = "scope_id", length = 128)
    private String scopeId;

    @Column(name = "max_unassigned_minutes", nullable = false)
    @Builder.Default
    private int maxUnassignedMinutes = 30;

    @Column(name = "breach_warning_percentage", nullable = false)
    @Builder.Default
    private int breachWarningPercentage = 75;

    @Column(name = "backlog_warning_threshold", nullable = false)
    @Builder.Default
    private int backlogWarningThreshold = 25;

    @Column(name = "critical_resolution_minutes", nullable = false)
    @Builder.Default
    private int criticalResolutionMinutes = 120;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "updated_by", nullable = false, length = 128)
    private String updatedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}

