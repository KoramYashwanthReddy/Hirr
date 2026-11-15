package com.hyrrapp.common.recovery.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_backup_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportBackupPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false, unique = true, length = 64)
    private String policyId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "data_category", nullable = false, length = 64)
    private String dataCategory;

    @Column(name = "strategy", nullable = false, length = 64)
    private String strategy;

    @Column(name = "cron_expression", nullable = false, length = 64)
    private String cronExpression;

    @Column(name = "retention_days", nullable = false)
    private Integer retentionDays;

    @Column(name = "verification_level", nullable = false, length = 32)
    private String verificationLevel;

    @Column(name = "encryption_required", nullable = false)
    private Boolean encryptionRequired;

    @Column(name = "destination", nullable = false, length = 255)
    private String destination;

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
        if (encryptionRequired == null) encryptionRequired = true;
        if (retentionDays == null) retentionDays = 30;
        if (createdBy == null) createdBy = "system";
        if (updatedBy == null) updatedBy = "system";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

