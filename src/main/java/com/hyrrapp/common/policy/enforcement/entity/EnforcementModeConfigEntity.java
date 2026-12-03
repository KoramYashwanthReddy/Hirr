package com.hyrrapp.common.policy.enforcement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "iam_enforcement_mode_configs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnforcementModeConfigEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "scope_key", nullable = false, unique = true, length = 200)
    private String scopeKey;

    @Column(name = "domain_id", nullable = false, length = 80)
    private String domainId;

    @Column(name = "service_name", nullable = false, length = 120)
    private String serviceName;

    @Column(name = "operation_name", nullable = false, length = 120)
    private String operationName;

    @Column(name = "resource_type", nullable = false, length = 80)
    private String resourceType;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "current_mode", nullable = false, length = 32)
    private String currentMode;

    @Column(name = "adapter_id", nullable = false, length = 64)
    private String adapterId;

    @Column(name = "adapter_version", nullable = false, length = 32)
    private String adapterVersion;

    @Column(name = "release_id", length = 64)
    private String releaseId;

    @Column(name = "pilot_eligible", nullable = false)
    @Builder.Default
    private boolean pilotEligible = false;

    @Column(name = "pilot_cohort", length = 120)
    private String pilotCohort;

    @Column(name = "emergency_restricted", nullable = false)
    @Builder.Default
    private boolean emergencyRestricted = false;

    @Column(name = "security_revision", nullable = false)
    @Builder.Default
    private Long securityRevision = 1L;

    @Column(name = "updated_by", nullable = false, length = 160)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
