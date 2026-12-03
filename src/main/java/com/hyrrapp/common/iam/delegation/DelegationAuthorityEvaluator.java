package com.hyrrapp.common.iam.delegation;

import java.time.Instant;
import java.util.List;
import static com.hyrrapp.common.iam.delegation.DelegationModels.*;

/** Fail-closed evaluator. Its result is a contribution for the canonical pipeline, never a standalone grant. */
public final class DelegationAuthorityEvaluator {
    public Evaluation evaluate(DelegationEntity delegation, boolean canonicalAuthoritiesReady, boolean permissionPresent) {
        if (!canonicalAuthoritiesReady) return new Evaluation(false, "CANONICAL_DELEGATION_AUTHORITIES_UNAVAILABLE", delegation.getId(), delegation.getSecurityRevision());
        if (delegation.getStatus() != Status.ACTIVE) return new Evaluation(false, "DELEGATION_NOT_ACTIVE", delegation.getId(), delegation.getSecurityRevision());
        if (!delegation.getExpiresAt().isAfter(Instant.now())) return new Evaluation(false, "DELEGATION_EXPIRED", delegation.getId(), delegation.getSecurityRevision());
        if (!permissionPresent) return new Evaluation(false, "PERMISSION_NOT_DELEGATED", delegation.getId(), delegation.getSecurityRevision());
        return new Evaluation(false, "CANONICAL_EFFECTIVE_PERMISSION_PIPELINE_REQUIRED", delegation.getId(), delegation.getSecurityRevision());
    }

    public List<String> activationBlockers(boolean registryReady, boolean grantBoundaryReady) {
        // Policy V1.0.0 is an explicit deny, not a readiness condition.  Keep the
        // dependencies visible for operations without implying a future allow.
        return List.of("DELEGATION_ACTIVATION_DISABLED_BY_POLICY_V1_0_0",
                "CANONICAL_PERMISSION_AUTHORITY_UNAVAILABLE",
                "PERSISTED_GRANT_BOUNDARY_AUTHORITY_UNAVAILABLE");
    }
}
