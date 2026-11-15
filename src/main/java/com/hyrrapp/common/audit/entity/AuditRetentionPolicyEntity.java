package com.hyrrapp.common.audit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_audit_retention_policies")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditRetentionPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false, unique = true, length = 64)
    private String policyId;

    @Column(name = "policy_name", nullable = false, length = 150)
    private String policyName;

    @Column(name = "record_category", nullable = false, length = 64)
    private String recordCategory;

    @Column(name = "retention_duration_days", nullable = false)
    private Integer retentionDurationDays;

    @Column(name = "effective_date", nullable = false)
    private Instant effectiveDate;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "approval_status", nullable = false, length = 32)
    private String approvalStatus; // PROPOSED, APPROVED, DEPRECATED

    @Column(name = "policy_owner", nullable = false, length = 255)
    private String policyOwner;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "legal_basis", length = 200)
    private String legalBasis;

    @Column(name = "post_retention_action", nullable = false, length = 32)
    private String postRetentionAction; // ARCHIVE, ANONYMIZE, DELETE

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
        if (effectiveDate == null) {
            effectiveDate = Instant.now();
        }
        if (version == null) {
            version = 1;
        }
        if (approvalStatus == null) {
            approvalStatus = "PROPOSED";
        }
        if (postRetentionAction == null) {
            postRetentionAction = "ARCHIVE";
        }
        if (companyScope == null) {
            companyScope = "GLOBAL";
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }
}

