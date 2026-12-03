package com.hyrrapp.common.contract.grantboundary;

import java.time.Instant;
import java.util.Objects;
import static com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels.*;

/** Matches an exact persisted boundary; upstream identity, approvals and constraints must also pass. */
final class GrantBoundaryMatcher {
    boolean matches(GrantBoundaryEntity boundary, GrantRequest request, Long actorId, Instant now) {
        if (boundary == null || request == null || actorId == null || now == null || request.operation() == null
                || request.scopeType() == null || boundary.getValidFrom() == null || boundary.getValidUntil() == null) return false;
        String identifier = switch (request.operation()) {
            case ASSIGN_ROLE, REVOKE_ROLE -> request.canonicalRole();
            case ASSIGN_DIRECT_PERMISSION, REVOKE_DIRECT_PERMISSION -> request.canonicalPermission();
        };
        return identifier != null && !identifier.isBlank() && Objects.equals(boundary.getActorId(), actorId)
                && Objects.equals(boundary.getTargetId(), request.targetPrincipalId())
                && Objects.equals(boundary.getTenantId(), request.tenantId())
                && Objects.equals(boundary.getScopeType(), request.scopeType().name())
                && Objects.equals(boundary.getOperation(), request.operation().name())
                && Objects.equals(boundary.getCanonicalIdentifier(), identifier)
                && "ACTIVE".equals(boundary.getStatus())
                && boundary.getApprovalReference() != null && !boundary.getApprovalReference().isBlank()
                && boundary.getValidUntil().isAfter(boundary.getValidFrom())
                && !now.isBefore(boundary.getValidFrom()) && now.isBefore(boundary.getValidUntil());
    }
}
