package com.hyrrapp.modules.integration.environment.entity;

import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_config_validations",
        indexes = {
                @Index(name = "idx_integ_cfg_val_cfg", columnList = "config_id, validated_at"),
                @Index(name = "idx_integ_cfg_val_env_inst", columnList = "environment_id, instance_id, validated_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationConfigValidationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_id", nullable = false)
    private Long configId;

    @Column(name = "environment_id", nullable = false)
    private Long environmentId;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 30)
    private ConfigValidationStatus result;

    @Column(name = "findings_json", columnDefinition = "TEXT")
    private String findingsJson;

    @Column(name = "error_summary", length = 1000)
    private String errorSummary;

    @Column(name = "validated_by", nullable = false, length = 100)
    private String validatedBy;

    @Column(name = "validated_at", nullable = false)
    private LocalDateTime validatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.validatedAt == null) {
            this.validatedAt = LocalDateTime.now();
        }
    }
}
