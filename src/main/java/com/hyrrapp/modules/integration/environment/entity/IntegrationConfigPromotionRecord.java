package com.hyrrapp.modules.integration.environment.entity;

import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.model.PromotionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_config_promotions",
        indexes = {
                @Index(name = "idx_integ_cfg_prom_envs", columnList = "source_env_id, target_env_id"),
                @Index(name = "idx_integ_cfg_prom_inst", columnList = "instance_id, created_at"),
                @Index(name = "idx_integ_cfg_prom_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationConfigPromotionRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_env_id", nullable = false)
    private Long sourceEnvId;

    @Column(name = "target_env_id", nullable = false)
    private Long targetEnvId;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Column(name = "source_config_id")
    private Long sourceConfigId;

    @Column(name = "target_config_id")
    private Long targetConfigId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private PromotionStatus status = PromotionStatus.REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_result", length = 30)
    private ConfigValidationStatus validationResult;

    @Column(name = "change_summary", length = 2000)
    private String changeSummary;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "promoted_by", nullable = false, length = 100)
    private String promotedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = PromotionStatus.REQUESTED;
        }
    }
}
