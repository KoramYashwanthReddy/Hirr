package com.hyrrapp.common.contract.grantboundary;

import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permissionconstraint.PermissionConstraintService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels.*;

/**
 * The sole grant-activation gate for canonical access assignments. It is deliberately
 * fail-closed until the canonical registries and persisted boundary authority are ready.
 */
@Service
@RequiredArgsConstructor
public class GrantAuthorityService {
    private final RoleRegistryService roles;
    private final PermissionRegistryService permissions;
    private final PermissionConstraintService constraints;

    public GrantDecision evaluate(GrantRequest request, UserPrincipal actor) {
        validate(request, actor);
        List<String> blockers = new ArrayList<>();
        if (!roles.policy().productionActivationEnabled()) blockers.add("CANONICAL_ROLE_AUTHORITY_UNAVAILABLE");
        if (!permissions.policy().productionActivationEnabled()) blockers.add("CANONICAL_PERMISSION_AUTHORITY_UNAVAILABLE");
        if (!constraints.policy().dependencyEnforcementEnabled()
                || !constraints.policy().conflictEnforcementEnabled()
                || !constraints.policy().denyEnforcementEnabled()) {
            blockers.add("PERMISSION_CONSTRAINT_AUTHORITY_UNAVAILABLE");
        }
        blockers.add("PERSISTED_GRANT_BOUNDARY_AUTHORITY_UNAVAILABLE");
        return new GrantDecision(CanonicalSecurityContracts.DecisionOutcome.DENY,
                "GRANT_AUTHORITY_UNAVAILABLE", List.copyOf(blockers), Instant.now());
    }

    public void requireAuthorized(GrantRequest request, UserPrincipal actor) {
        GrantDecision decision = evaluate(request, actor);
        if (decision.outcome() != CanonicalSecurityContracts.DecisionOutcome.ALLOW) {
            throw new AccessDeniedException("Grant authority is unavailable for this operation");
        }
    }

    private void validate(GrantRequest request, UserPrincipal actor) {
        if (request == null || request.operation() == null || request.scopeType() == null
                || request.targetPrincipalId() == null || request.requestId() == null || request.requestId().isBlank()) {
            throw new BadRequestException("Grant authority request is incomplete");
        }
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
        if (request.scopeType() == com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.COMPANY
                && request.tenantId() == null) {
            throw new BadRequestException("Company grant authority requires a tenant");
        }
        if (request.scopeType() == com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM
                && request.tenantId() != null) {
            throw new BadRequestException("Platform grant authority cannot carry a tenant");
        }
    }
}
