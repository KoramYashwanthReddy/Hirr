package com.hyrrapp.modules.integration.environment.entity;

import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_environment_configs",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_integ_env_cfg_version", columnNames = {"environment_id", "instance_id", "config_version"})
        },
        indexes = {
                @Index(name = "idx_integ_env_cfg_env_inst", columnList = "environment_id, instance_id"),
                @Index(name = "idx_integ_env_cfg_active", columnList = "environment_id, instance_id, is_active"),
                @Index(name = "idx_integ_env_cfg_status", columnList = "config_status"),
                @Index(name = "idx_integ_env_cfg_val_status", columnList = "validation_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationEnvironmentConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "environment_id", nullable = false)
    private Long environmentId;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "config_status", nullable = false, length = 30)
    @Builder.Default
    private ConfigLifecycleStatus configStatus = ConfigLifecycleStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_status", nullable = false, length = 30)
    @Builder.Default
    private ConfigValidationStatus validationStatus = ConfigValidationStatus.PENDING;

    @Column(name = "config_version", nullable = false)
    @Builder.Default
    private Integer configVersion = 1;

    /**
     * Non-secret JSON configuration parameters (endpoints, channel IDs, filters, poll intervals).
     * Secrets and raw tokens MUST NEVER be stored in this column.
     */
    @Column(name = "config_data", columnDefinition = "TEXT")
    private String configData;

    /**
     * Safe reference alias to an authorized credential in IntegrationCredentialVault.
     * Raw credentials MUST NEVER be stored here.
     */
    @Column(name = "credential_reference", length = 150)
    private String credentialReference;

    @Column(name = "last_validated_at")
    private LocalDateTime lastValidatedAt;

    @Column(name = "validation_summary", length = 1000)
    private String validationSummary;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = false;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "activated_by", length = 100)
    private String activatedBy;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "parent_config_id")
    private Long parentConfigId;

    @Column(name = "change_summary", length = 1000)
    private String changeSummary;

    @Enumerated(EnumType.STRING)
    @Column(name = "change_classification", length = 40)
    private com.hyrrapp.modules.integration.versioning.model.ChangeClassification changeClassification;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", length = 20)
    private com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel riskLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", length = 30, nullable = false)
    @Builder.Default
    private com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus approvalStatus = com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus.NOT_REQUIRED;

    @Column(name = "config_checksum", length = 64)
    private String configChecksum;

    @Enumerated(EnumType.STRING)
    @Column(name = "compatibility_status", length = 30)
    private com.hyrrapp.modules.integration.versioning.model.CompatibilityAssessmentStatus compatibilityStatus;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.configStatus == null) {
            this.configStatus = ConfigLifecycleStatus.DRAFT;
        }
        if (this.validationStatus == null) {
            this.validationStatus = ConfigValidationStatus.PENDING;
        }
        if (this.approvalStatus == null) {
            this.approvalStatus = com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus.NOT_REQUIRED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
