package com.hyrrapp.common.release.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_release_definitions")
public class SupportReleaseDefinitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "release_id", nullable = false, unique = true, length = 64)
    private String releaseId;

    @Column(name = "release_version", nullable = false, length = 32)
    private String releaseVersion;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "target_environment", nullable = false, length = 64)
    private String targetEnvironment; // DEVELOPMENT, STAGING, PRODUCTION

    @Column(name = "artifact_id", nullable = false, length = 64)
    private String artifactId;

    @Column(name = "artifact_digest", nullable = false, length = 128)
    private String artifactDigest;

    @Column(name = "commit_sha", nullable = false, length = 64)
    private String commitSha;

    @Column(name = "branch", nullable = false, length = 128)
    private String branch;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // DRAFT, VALIDATING, READY_FOR_APPROVAL, APPROVED, DEPLOYING, VERIFIED_HEALTHY, SUCCEEDED, FAILED, ROLLBACK_REQUIRED, ROLLED_BACK

    @Column(name = "approval_status", nullable = false, length = 32)
    private String approvalStatus; // PENDING, APPROVED, REJECTED

    @Column(name = "approved_by", length = 128)
    private String approvedBy;

    @Column(name = "two_person_approver", length = 128)
    private String twoPersonApprover;

    @Column(name = "database_migration_required", nullable = false)
    private Boolean databaseMigrationRequired;

    @Column(name = "database_compatibility_status", nullable = false, length = 64)
    private String databaseCompatibilityStatus; // COMPATIBLE, EXPAND_CONTRACT_REQUIRED, INCOMPATIBLE

    @Column(name = "deployment_strategy", nullable = false, length = 64)
    private String deploymentStrategy;

    @Column(name = "change_summary", columnDefinition = "TEXT")
    private String changeSummary;

    @Column(name = "health_status", nullable = false, length = 32)
    private String healthStatus;

    @Column(name = "automated_tests_passed", nullable = false)
    private Boolean automatedTestsPassed;

    @Column(name = "contract_compatible", nullable = false)
    private Boolean contractCompatible;

    @Column(name = "rollback_eligible", nullable = false)
    private Boolean rollbackEligible;

    @Column(name = "previous_release_id", length = 64)
    private String previousReleaseId;

    @Column(name = "deployed_at")
    private OffsetDateTime deployedAt;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    // Aliases for cleaner service layer mapping
    public String getVersion() {
        return releaseVersion;
    }

    public void setVersion(String version) {
        this.releaseVersion = version;
    }

    public String getBuildArtifactDigest() {
        return artifactDigest;
    }

    public void setBuildArtifactDigest(String buildArtifactDigest) {
        this.artifactDigest = buildArtifactDigest;
    }

    public boolean isAutomatedTestsPassed() {
        return Boolean.TRUE.equals(automatedTestsPassed);
    }

    public boolean isContractCompatible() {
        return Boolean.TRUE.equals(contractCompatible);
    }

    public boolean isDbMigrationCompatible() {
        return !"INCOMPATIBLE".equalsIgnoreCase(databaseCompatibilityStatus);
    }

    public void setDbMigrationCompatible(boolean compatible) {
        this.databaseCompatibilityStatus = compatible ? "COMPATIBLE" : "INCOMPATIBLE";
    }

    public boolean isRollbackEligible() {
        return Boolean.TRUE.equals(rollbackEligible);
    }

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
        if (targetEnvironment == null) targetEnvironment = "STAGING";
        if (status == null) status = "READY_FOR_APPROVAL";
        if (approvalStatus == null) approvalStatus = "PENDING";
        if (databaseMigrationRequired == null) databaseMigrationRequired = false;
        if (databaseCompatibilityStatus == null) databaseCompatibilityStatus = "COMPATIBLE";
        if (deploymentStrategy == null) deploymentStrategy = "ROLLING";
        if (healthStatus == null) healthStatus = "PENDING";
        if (automatedTestsPassed == null) automatedTestsPassed = true;
        if (contractCompatible == null) contractCompatible = true;
        if (rollbackEligible == null) rollbackEligible = (previousReleaseId != null && !previousReleaseId.isBlank());
        if (branch == null) branch = "main";
        if (createdBy == null) createdBy = "release-engineer";
        if (name == null) name = (releaseVersion != null ? "Release " + releaseVersion : "Release");
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}
