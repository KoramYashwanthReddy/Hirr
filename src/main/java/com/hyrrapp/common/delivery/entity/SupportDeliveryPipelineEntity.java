package com.hyrrapp.common.delivery.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_delivery_pipelines")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportDeliveryPipelineEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pipeline_id", nullable = false, unique = true, length = 64)
    private String pipelineId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "branch_pattern", nullable = false, length = 128)
    private String branchPattern;

    @Column(name = "target_environment", nullable = false, length = 64)
    private String targetEnvironment;

    @Column(name = "auto_deploy", nullable = false)
    private Boolean autoDeploy;

    @Column(name = "quality_gate_profile", nullable = false, length = 64)
    private String qualityGateProfile;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "updated_by", nullable = false, length = 128)
    private String updatedBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
        if (enabled == null) enabled = true;
        if (autoDeploy == null) autoDeploy = false;
        if (qualityGateProfile == null) qualityGateProfile = "STRICT";
        if (createdBy == null) createdBy = "system";
        if (updatedBy == null) updatedBy = "system";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

