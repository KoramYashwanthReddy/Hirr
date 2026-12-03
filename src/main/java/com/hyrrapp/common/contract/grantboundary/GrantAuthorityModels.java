package com.hyrrapp.common.contract.grantboundary;

import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;
import java.util.List;

public final class GrantAuthorityModels {
    private GrantAuthorityModels() { }

    public enum Operation { ASSIGN_ROLE, ASSIGN_DIRECT_PERMISSION, REVOKE_ROLE, REVOKE_DIRECT_PERMISSION }

    public record GrantRequest(
            @NotNull Operation operation,
            @Positive Long targetPrincipalId,
            @NotNull ScopeType scopeType,
            @Positive Long tenantId,
            String canonicalRole,
            String canonicalPermission,
            @NotBlank String requestId) { }

    public record GrantDecision(
            CanonicalSecurityContracts.DecisionOutcome outcome,
            String reasonCode,
            List<String> failedPrerequisites,
            Instant evaluatedAt) { }
}
