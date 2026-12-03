package com.hyrrapp.common.contract.effectivepermission;

import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;
import java.util.List;

public final class EffectivePermissionModels {
    private EffectivePermissionModels() { }

    public enum EvaluationMode { CONTRIBUTION_RESOLUTION, PERMISSION_INSPECTION, SHADOW_EVALUATION, CONTROLLED_TEST }
    public enum ScopeType { PLATFORM, COMPANY }
    public enum ResolutionStatus { RESOLVED, PARTIAL, BLOCKED, INDETERMINATE }
    public enum ContributionEffect { ALLOW, DENY }

    public record AuthorizationRequest(
            @NotBlank String requestId,
            @Positive Long principalId,
            @Positive Long tenantId,
            @NotBlank String permission,
            @NotNull ScopeType scopeType,
            String scopeId,
            String resourceType,
            String resourceId,
            String correlationId,
            @NotNull EvaluationMode mode,
            Boolean existingDecision,
            @NotBlank String contractVersion) { }

    public record Contribution(
            String contributionId,
            String sourceType,
            String sourceReference,
            String permission,
            ContributionEffect effect,
            ScopeType scopeType,
            Long tenantId,
            String scopeId,
            List<String> rolePath,
            String status,
            String reason) { }

    public record Resolution(
            Long principalId,
            Long tenantId,
            ScopeType scopeType,
            List<String> directRoles,
            List<String> inheritedRoles,
            List<Contribution> allows,
            List<Contribution> denies,
            List<String> validatedPermissions,
            List<String> restrictions,
            ResolutionStatus status,
            String versionVector,
            List<String> failures) { }

    public record Decision(
            String decisionId,
            CanonicalSecurityContracts.DecisionOutcome outcome,
            CanonicalSecurityContracts.DecisionOutcome candidateOutcome,
            String permission,
            String reasonCode,
            String authorityReference,
            ScopeType scopeType,
            Long tenantId,
            List<String> obligations,
            ResolutionStatus resolutionStatus,
            String correlationId,
            Instant evaluatedAt,
            String contractVersion,
            Boolean discrepancyDetected) { }
}
