package com.hyrrapp.common.policy.enforcement.dto;

import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.AdapterLifecycleState;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.DiscrepancyLifecycleState;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ReadinessDecision;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService.ParityCoverageReport;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Explicit REST DTO contracts for Module 40 enforcement APIs (never exposing raw JPA entities).
 */
public final class EnforcementDtos {
    private EnforcementDtos() { }

    public record EnforcementOverviewDto(
            int registeredAdapters,
            int compatibleAdapters,
            int incompatibleAdapters,
            int discoveredEnforcementPoints,
            int verifiedEnforcementPoints,
            int missingEnforcementPoints,
            int totalConsumers,
            int acknowledgedConsumers,
            int staleConsumers,
            long shadowEvaluations,
            long decisionComparisons,
            double comparabilityPct,
            long unresolvedSecurityDiscrepancies,
            ReadinessDecision module40Readiness,
            ReadinessDecision phase08Readiness,
            List<String> supportedObligations,
            Instant generatedAt
    ) { }

    public record DomainAdapterDto(
            String id,
            String domainId,
            String owningModule,
            String owningService,
            String adapterVersion,
            Set<String> supportedResources,
            Set<String> supportedActions,
            Set<String> supportedPermissions,
            Set<String> requiredContext,
            Set<String> supportedObligations,
            Set<String> supportedModes,
            String compatibilityStatus,
            List<String> compatibilityFindings,
            String lifecycleState,
            String verificationStatus,
            Long securityRevision,
            String registeredBy,
            Instant updatedAt
    ) { }

    public record EnforcementPointDto(
            String id,
            String domainId,
            String adapterId,
            String layer,
            String location,
            String resourceType,
            String actionName,
            String canonicalPermission,
            List<String> requiredObligations,
            boolean obligationCompatible,
            boolean enforcedVerified,
            boolean missingEnforcement,
            String verificationEvidence
    ) { }

    public record RegisterAdapterRequest(
            @NotBlank @Size(max = 64) String adapterId,
            @NotBlank @Size(max = 80) String domainId,
            @NotBlank @Size(max = 120) String owningModule,
            @NotBlank @Size(max = 120) String owningService,
            @NotBlank @Size(max = 32) String adapterVersion,
            @NotNull Set<String> supportedResources,
            @NotNull Set<String> supportedActions,
            @NotNull Set<String> supportedPermissions,
            @NotNull Set<String> requiredContext,
            @NotNull Set<String> supportedObligations,
            Set<EnforcementMode> supportedModes
    ) { }

    public record TransitionAdapterLifecycleRequest(
            @NotNull AdapterLifecycleState targetState
    ) { }

    public record SuspendAdapterRequest(
            @NotBlank @Size(max = 300) String reason
    ) { }

    public record EnforcementModeConfigDto(
            String id,
            String scopeKey,
            String domainId,
            String serviceName,
            String operationName,
            String resourceType,
            Long companyId,
            String currentMode,
            String adapterId,
            String adapterVersion,
            String releaseId,
            boolean pilotEligible,
            String pilotCohort,
            boolean emergencyRestricted,
            Long securityRevision,
            String updatedBy,
            Instant updatedAt,
            Long version
    ) { }

    public record ModeTransitionRequest(
            @NotBlank String domainId,
            @NotBlank String serviceName,
            @NotBlank String operationName,
            @NotBlank String resourceType,
            Long companyId,
            @NotNull EnforcementMode proposedMode,
            String pilotCohort,
            @NotBlank @Size(max = 400) String reason,
            Long expectedVersion
    ) { }

    public record EmergencyRestrictionRequest(
            @NotBlank String domainId,
            @NotBlank String serviceName,
            @NotBlank String operationName,
            @NotBlank String resourceType,
            Long companyId,
            @NotBlank @Size(max = 400) String reason
    ) { }

    public record PolicyConsumerDto(
            String id,
            String serviceName,
            String domainId,
            String evaluatorVersion,
            String adapterId,
            String adapterVersion,
            String expectedReleaseId,
            String acknowledgedReleaseId,
            Long acknowledgedSequence,
            String acknowledgedDigest,
            Long policyRevision,
            Long securityRevision,
            String status,
            Instant lastAcknowledgedAt,
            Instant lastReconciledAt
    ) { }

    public record ShadowEvaluationDto(
            String id,
            String correlationId,
            Long companyId,
            String domainId,
            String adapterId,
            String enforcementPointId,
            String resourceType,
            String actionName,
            String legacyOutcome,
            String canonicalOutcome,
            String completeness,
            String policyReleaseId,
            Long policyRevision,
            String evaluatorVersion,
            String adapterVersion,
            boolean sampled,
            boolean isolationVerified,
            Instant evaluatedAt
    ) { }

    public record DecisionComparisonDto(
            String id,
            String shadowEvaluationId,
            Long companyId,
            String domainId,
            String adapterId,
            String enforcementPointId,
            String legacyOutcome,
            String canonicalOutcome,
            String classification,
            String comparabilityStatus,
            boolean obligationDiscrepancy,
            boolean fieldDiscrepancy,
            boolean tenantDiscrepancy,
            boolean resourceDiscrepancy,
            boolean authDiscrepancy,
            boolean explicitDenyDiscrepancy,
            boolean grantBoundaryDiscrepancy,
            String policyReleaseId,
            Long securityRevision,
            String evidenceDigest,
            String reproducedSimulationId,
            Instant comparedAt
    ) { }

    public record DiscrepancyDto(
            String id,
            String dedupKey,
            Long companyId,
            String domainId,
            String adapterId,
            String enforcementPointId,
            String classification,
            String severity,
            String lifecycleState,
            String baselineOutcome,
            String canonicalOutcome,
            String changedRestrictionsJson,
            String policyReleaseId,
            Long securityRevision,
            String ownerId,
            String remediationEvidence,
            String intentionalApprovalActor,
            String intentionalJustification,
            Long occurrenceCount,
            Instant detectedAt,
            Instant updatedAt
    ) { }

    public record AssignDiscrepancyRequest(@NotBlank String ownerId) { }

    public record UpdateDiscrepancyStatusRequest(
            @NotNull DiscrepancyLifecycleState nextState,
            @Size(max = 900) String remediationEvidence
    ) { }

    public record IntentionalDifferenceRequest(
            @NotBlank @Size(max = 450) String justification
    ) { }

    public record ParitySummaryDto(
            ParityCoverageReport coverage,
            List<DecisionComparisonDto> recentComparisons
    ) { }
}
