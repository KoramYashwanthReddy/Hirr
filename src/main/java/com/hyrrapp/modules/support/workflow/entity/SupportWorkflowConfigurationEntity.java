package com.hyrrapp.modules.support.workflow.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_workflow_configurations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_swc_config_id", columnNames = {"config_id"}),
                @UniqueConstraint(name = "uk_swc_name_scope", columnNames = {"name", "scope_type", "scope_id"})
        },
        indexes = {
                @Index(name = "idx_swc_config_id", columnList = "config_id"),
                @Index(name = "idx_swc_type_scope", columnList = "config_type, scope_type, scope_id"),
                @Index(name = "idx_swc_lifecycle", columnList = "lifecycle_state")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportWorkflowConfigurationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_id", nullable = false, unique = true, length = 64)
    private String configId;

    @Column(name = "config_type", nullable = false, length = 64)
    private String configType;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "scope_type", nullable = false, length = 32)
    @Builder.Default
    private String scopeType = "GLOBAL";

    @Column(name = "scope_id", length = 128)
    private String scopeId;

    @Column(name = "current_published_version", nullable = false)
    @Builder.Default
    private int currentPublishedVersion = 0;

    @Column(name = "draft_revision", nullable = false)
    @Builder.Default
    private int draftRevision = 1;

    @Column(name = "lifecycle_state", nullable = false, length = 32)
    @Builder.Default
    private String lifecycleState = "DRAFT";

    @Column(name = "schema_version", nullable = false, length = 32)
    @Builder.Default
    private String schemaVersion = "1.0";

    @Column(name = "draft_payload", columnDefinition = "TEXT")
    private String draftPayload;

    @Column(name = "last_validated_at")
    private LocalDateTime lastValidatedAt;

    @Column(name = "last_validated_by", length = 128)
    private String lastValidatedBy;

    @Column(name = "validation_errors", columnDefinition = "TEXT")
    private String validationErrors;

    @Column(name = "created_by", nullable = false, length = 128)
    @Builder.Default
    private String createdBy = "SYSTEM_BOOTSTRAP";

    @Column(name = "updated_by", nullable = false, length = 128)
    @Builder.Default
    private String updatedBy = "SYSTEM_BOOTSTRAP";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

