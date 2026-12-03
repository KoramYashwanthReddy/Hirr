package com.hyrrapp.common.iam.compliance;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

public final class ComplianceGovernanceModels {
    private ComplianceGovernanceModels() { }

    public enum FrameworkCode { ISO_27001, SOC_2, GDPR, DPDP_ACT, CUSTOM }
    public enum ComplianceScopeType { PLATFORM, COMPANY }
    public enum PolicyStatus { DRAFT, ACTIVE, SUPERSEDED, RETIRED }
    public enum ImplementationState { CONFIGURED, IMPLEMENTED, VERIFIED, UNVERIFIED }
    public enum EffectivenessStatus { NOT_ASSESSED, EFFECTIVE, PARTIALLY_EFFECTIVE, INEFFECTIVE, GAP_IDENTIFIED }
    public enum CollectionMode { AUTOMATED_IAM, MANUAL_SUBMISSION }
    public enum SourceModule {
        IAM_REGISTRY, GRANT_BOUNDARY, TEMPORAL_M43, PAM_M44, SOD_M45,
        JML_M46, CERTIFICATION_M47, ACCESS_RISK_M48, MANUAL
    }
    public enum EvidenceStatus { COLLECTED, MISSING, OUTDATED, INCOMPLETE, FAILED, VALIDATED, REJECTED }
    public enum AssessmentStatus { DRAFT, IN_REVIEW, COMPLETED, GAP_OPEN, GAP_REMEDIATED }

    public record CreatePolicyRequest(
            @NotBlank @Size(max = 64) String policyCode,
            @NotBlank @Size(max = 180) String title,
            @NotBlank @Size(max = 32) String policyVersion,
            @NotNull ComplianceScopeType scopeType,
            @Positive Long tenantId,
            @Positive Integer retentionDays,
            @Positive Integer reviewFrequencyDays
    ) { }

    public record PolicyResponse(
            Long id, String policyCode, String title, String policyVersion,
            ComplianceScopeType scopeType, Long tenantId, PolicyStatus status,
            Integer retentionDays, Integer reviewFrequencyDays, Long ownerId,
            Long approvedBy, Instant approvedAt, long version, Instant createdAt
    ) { }

    public record CreateControlRequest(
            @NotBlank @Size(max = 64) String controlCode,
            @NotNull FrameworkCode frameworkCode,
            @NotBlank @Size(max = 32) String frameworkVersion,
            @NotBlank @Size(max = 80) String requirementRef,
            @NotBlank @Size(max = 180) String title,
            @NotBlank @Size(max = 1000) String description,
            @NotBlank @Size(max = 64) String controlDomain,
            @NotNull ComplianceScopeType scopeType,
            @Positive Long tenantId,
            @Positive Long policyId,
            @NotNull @Positive Long ownerId,
            Instant reviewDueAt
    ) { }

    public record ControlResponse(
            Long id, String controlCode, FrameworkCode frameworkCode, String frameworkVersion,
            String requirementRef, String title, String description, String controlDomain,
            ComplianceScopeType scopeType, Long tenantId, Long policyId, Long ownerId,
            ImplementationState implementationState, EffectivenessStatus effectivenessStatus,
            Instant reviewDueAt, Instant lastAssessedAt, long version, Instant createdAt
    ) { }

    public record CollectEvidenceRequest(
            @NotNull @Positive Long controlId,
            @NotNull SourceModule sourceModule,
            @Positive Integer freshnessDays
    ) { }

    public record SubmitManualEvidenceRequest(
            @NotNull @Positive Long controlId,
            @NotBlank @Size(max = 180) String provenanceRef,
            @NotBlank @Size(max = 4000) String payloadJson,
            @Positive Integer freshnessDays,
            @Size(max = 200) String maskedFieldsNote
    ) { }

    public record ValidateEvidenceRequest(
            @NotNull Boolean approved,
            @NotBlank @Size(max = 500) String notes,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record LegalHoldRequest(
            @NotNull Boolean enabled,
            @NotBlank @Size(max = 300) String reason,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record EvidenceResponse(
            Long id, String evidenceCode, Long controlId, Long tenantId,
            CollectionMode collectionMode, SourceModule sourceModule, String provenanceRef,
            String payloadJson, String sha256Digest, EvidenceStatus evidenceStatus,
            Long submittedBy, Long validatedBy, Instant validatedAt, Instant collectedAt,
            Instant expiresAt, boolean legalHold, String legalHoldReason, Instant retentionUntil,
            String maskedFieldsNote, long version
    ) { }

    public record AssessControlRequest(
            @NotNull @Positive Long controlId,
            @NotNull EffectivenessStatus effectivenessResult,
            @Size(max = 500) String gapSummary,
            @Size(max = 500) String remediationPlan,
            @Size(max = 120) String idempotencyKey
    ) { }

    public record AssessmentResponse(
            Long id, String assessmentCode, Long controlId, Long tenantId, Long assessorId,
            AssessmentStatus assessmentStatus, EffectivenessStatus effectivenessResult,
            String gapSummary, String remediationPlan, String evidenceSnapshotDigest,
            Instant assessedAt, long version
    ) { }

    public record EvidencePackageExportResponse(
            Long controlId, String controlCode, FrameworkCode frameworkCode,
            String frameworkVersion, String exportedBy, Instant exportedAt,
            String packageDigest, int evidenceCount, List<EvidenceResponse> evidence
    ) { }

    public record ComplianceHistoryResponse(
            Long id, Long policyId, Long controlId, Long evidenceId, Long assessmentId,
            Long tenantId, String eventType, String previousStatus, String newStatus,
            Long actorId, String actorUsername, String details, Instant createdAt
    ) { }

    public record ComplianceDashboardResponse(
            long configuredControlsCount,
            long implementedControlsCount,
            long verifiedControlsCount,
            long unverifiedControlsCount,
            long effectiveControlsCount,
            long gapControlsCount,
            long missingOrOutdatedEvidenceCount,
            long validatedEvidenceCount,
            long legalHoldEvidenceCount,
            boolean delegationEnabled,
            boolean redisEnabled,
            List<String> unresolvedRecoveryBlockers
    ) { }
}
