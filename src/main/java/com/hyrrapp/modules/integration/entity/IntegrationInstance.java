package com.hyrrapp.modules.integration.entity;

import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "integration_instances",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_integration_instances_key", columnNames = {"instance_key"})
        },
        indexes = {
                @Index(name = "idx_integ_inst_scope_company", columnList = "scope, company_id"),
                @Index(name = "idx_integ_inst_scope_user", columnList = "scope, user_id"),
                @Index(name = "idx_integ_inst_provider", columnList = "provider_id"),
                @Index(name = "idx_integ_inst_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationInstance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "instance_key", nullable = false, length = 64)
    private String instanceKey;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 30)
    private IntegrationScope scope;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private IntegrationLifecycleState status = IntegrationLifecycleState.NOT_CONFIGURED;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private boolean enabled = true;

    /**
     * Non-secret JSON configuration parameters (e.g. channels, filters, endpoints).
     * Secrets and OAuth tokens MUST NEVER be stored in this column.
     */
    @Column(name = "config_metadata", columnDefinition = "TEXT")
    private String configMetadata;

    @Column(name = "status_message", length = 500)
    private String statusMessage;

    @Column(name = "last_health_checked_at")
    private LocalDateTime lastHealthCheckedAt;

    @Column(name = "last_validated_at")
    private LocalDateTime lastValidatedAt;

    @Column(name = "last_validation_status", length = 30)
    private String lastValidationStatus;

    @Column(name = "last_error_summary", length = 500)
    private String lastErrorSummary;

    @Enumerated(EnumType.STRING)
    @Column(name = "health_status", nullable = false, length = 30)
    @Builder.Default
    private com.hyrrapp.modules.integration.model.IntegrationHealthStatus healthStatus = com.hyrrapp.modules.integration.model.IntegrationHealthStatus.UNKNOWN;

    @Column(name = "decommissioned_at")
    private LocalDateTime decommissionedAt;

    @Column(name = "decommission_reason", length = 500)
    private String decommissionReason;

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.instanceKey == null || this.instanceKey.isBlank()) {
            this.instanceKey = "inst-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        if (this.status == null) {
            this.status = IntegrationLifecycleState.NOT_CONFIGURED;
        }
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
