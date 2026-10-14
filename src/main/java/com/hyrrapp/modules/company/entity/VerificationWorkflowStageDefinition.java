package com.hyrrapp.modules.company.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "verification_workflow_stage_definitions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_wf_stage_ver_key", columnNames = {"workflow_version_id", "stage_key"})
        },
        indexes = {
                @Index(name = "idx_wf_stage_ver_id", columnList = "workflow_version_id"),
                @Index(name = "idx_wf_stage_order", columnList = "workflow_version_id, display_order")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationWorkflowStageDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workflow_version_id", nullable = false)
    private VerificationWorkflowVersion workflowVersion;

    @Column(name = "stage_key", nullable = false, length = 64)
    private String stageKey;

    @Column(name = "stage_name", nullable = false)
    private String stageName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    @Column(name = "is_mandatory", nullable = false)
    @Builder.Default
    private boolean isMandatory = true;

    @Column(name = "applicability_rule", nullable = false, length = 100)
    @Builder.Default
    private String applicabilityRule = "ALL";

    @Column(name = "prerequisites_json", columnDefinition = "TEXT")
    private String prerequisitesJson; // JSON array of stage keys, e.g. ["STAGE_1"]

    @Column(name = "required_fields_json", columnDefinition = "TEXT")
    private String requiredFieldsJson;

    @Column(name = "required_evidence_types_json", columnDefinition = "TEXT")
    private String requiredEvidenceTypesJson;

    @Column(name = "auto_review", nullable = false)
    @Builder.Default
    private boolean autoReview = false;

    @Column(name = "help_text", columnDefinition = "TEXT")
    private String helpText;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
