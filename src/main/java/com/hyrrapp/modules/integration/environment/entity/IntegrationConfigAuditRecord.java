package com.hyrrapp.modules.integration.environment.entity;

import com.hyrrapp.modules.integration.environment.model.ConfigAuditOperationType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_config_audits",
        indexes = {
                @Index(name = "idx_integ_cfg_aud_env", columnList = "environment_id, created_at"),
                @Index(name = "idx_integ_cfg_aud_inst", columnList = "instance_id, created_at"),
                @Index(name = "idx_integ_cfg_aud_performer", columnList = "performed_by, created_at"),
                @Index(name = "idx_integ_cfg_aud_type", columnList = "operation_type")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationConfigAuditRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 60)
    private ConfigAuditOperationType operationType;

    @Column(name = "environment_id")
    private Long environmentId;

    @Column(name = "instance_id")
    private Long instanceId;

    @Column(name = "config_id")
    private Long configId;

    @Column(name = "promotion_id")
    private Long promotionId;

    @Column(name = "performed_by", nullable = false, length = 100)
    private String performedBy;

    @Column(name = "user_role", length = 50)
    private String userRole;

    @Column(name = "tenant_id", length = 100)
    private String tenantId;

    /**
     * Sanitized operation summary. Secrets MUST NEVER appear in this column.
     */
    @Column(name = "details", length = 2000)
    private String details;

    @Column(name = "outcome", nullable = false, length = 30)
    @Builder.Default
    private String outcome = "SUCCESS";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.outcome == null) {
            this.outcome = "SUCCESS";
        }
    }
}
