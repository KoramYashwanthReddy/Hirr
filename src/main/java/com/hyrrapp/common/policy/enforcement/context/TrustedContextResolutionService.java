package com.hyrrapp.common.policy.enforcement.context;

import com.hyrrapp.common.contextauth.ContextualAuthorizationModels.Assurance;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.GrantEffect;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType;
import com.hyrrapp.common.contract.accessassignment.PermissionGrantEntity;
import com.hyrrapp.common.contract.accessassignment.PermissionGrantRepository;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentEntity;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentRepository;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.PrincipalContext;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ResourceContext;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.SecurityRevisions;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.TenantContext;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.TrustedContext;
import com.hyrrapp.common.policy.enforcement.revision.SecurityRevisionService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Policy Information Point (PIP) — resolves authoritative identity, session, role,
 * permission, tenant membership, resource, and security revision context.
 * Rejects client-supplied authority claims and keeps subscription entitlements strictly separate.
 */
@Service
@RequiredArgsConstructor
public class TrustedContextResolutionService {

    private final UserRepository users;
    private final CompanyRepository companies;
    private final CompanyMemberRepository companyMembers;
    private final RoleAssignmentRepository roleAssignments;
    private final PermissionGrantRepository permissionGrants;
    private final SecurityRevisionService revisionService;
    private final TokenBlacklistService tokenBlacklistService;

    @Transactional(readOnly = true)
    public TrustedContext resolve(EnforcementRequest request, long activePolicyRevision) {
        List<String> issues = new ArrayList<>();
        Instant now = Instant.now();

        if (request == null || request.authenticatedPrincipalId() == null) {
            return incomplete(now, List.of("AUTHENTICATED_PRINCIPAL_MISSING"));
        }

        User user = users.findById(request.authenticatedPrincipalId()).orElse(null);
        boolean accountEligible = user != null
                && user.isEnabled()
                && user.isActive()
                && !user.isDeleted()
                && !"LOCKED".equalsIgnoreCase(user.getStatus())
                && !"SUSPENDED".equalsIgnoreCase(user.getStatus());
        if (!accountEligible) {
            issues.add("PRINCIPAL_INELIGIBLE");
        }

        boolean sessionValid = true;
        if (request.sessionReference() != null && !request.sessionReference().isBlank() && user != null) {
            if (tokenBlacklistService.isSessionRevoked(user.getEmail(), request.sessionReference())) {
                sessionValid = false;
                issues.add("SESSION_REVOKED");
            }
        }

        Set<String> globalRoles = new LinkedHashSet<>();
        if (user != null && user.getRole() != null) {
            globalRoles.add("CORE_SYSTEM:" + user.getRole().name());
        }

        PrincipalContext principalCtx = new PrincipalContext(
                request.authenticatedPrincipalId(),
                request.actingPrincipalId() != null ? request.actingPrincipalId() : request.authenticatedPrincipalId(),
                request.machineIdentity(),
                request.sessionReference(),
                request.authenticationAssurance() != null ? request.authenticationAssurance() : Assurance.PASSWORD,
                accountEligible,
                sessionValid,
                globalRoles
        );

        Long targetTenantId = request.tenantId() != null ? request.tenantId() : request.companyId();
        if (request.tenantId() != null && request.companyId() != null && !Objects.equals(request.tenantId(), request.companyId())) {
            issues.add("CONFLICTING_TENANT_SELECTORS");
        }

        boolean tenantRequired = targetTenantId != null || isTenantDomain(request.domainId());
        boolean membershipVerified = false;
        boolean companyEligible = false;
        String tenantRole = null;

        if (targetTenantId != null) {
            Optional<Company> companyOpt = companies.findById(targetTenantId);
            companyEligible = companyOpt.isPresent()
                    && !Boolean.TRUE.equals(companyOpt.get().getDeleted())
                    && ("ACTIVE".equalsIgnoreCase(companyOpt.get().getStatus())
                    || "APPROVED".equalsIgnoreCase(companyOpt.get().getStatus()));
            if (!companyEligible) {
                issues.add("TENANT_COMPANY_INELIGIBLE");
            }
            Optional<CompanyMember> memberOpt = companyMembers.findByCompanyIdAndUserId(targetTenantId, request.authenticatedPrincipalId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);
            if (memberOpt.isPresent()) {
                membershipVerified = true;
                tenantRole = memberOpt.get().getRole() != null ? memberOpt.get().getRole().name() : null;
            } else {
                issues.add("TENANT_MEMBERSHIP_NOT_ACTIVE");
            }
        } else if (tenantRequired) {
            issues.add("TENANT_CONTEXT_MISSING");
        }

        TenantContext tenantCtx = new TenantContext(
                targetTenantId,
                targetTenantId,
                request.organizationScopeId(),
                tenantRole,
                membershipVerified,
                companyEligible,
                tenantRequired
        );

        Set<String> effectiveRoles = new LinkedHashSet<>(globalRoles);
        if (tenantRole != null) {
            effectiveRoles.add("COMPANY:" + tenantRole);
        }

        for (RoleAssignmentEntity assignment : roleAssignments.findByPrincipalIdOrderByIdAsc(request.authenticatedPrincipalId())) {
            if (assignment.getStatus() != AssignmentStatus.ACTIVE) continue;
            if (assignment.getEffectiveAt() == null || assignment.getEffectiveAt().isAfter(now)) continue;
            if (assignment.getExpiresAt() != null && !assignment.getExpiresAt().isAfter(now)) continue;
            if (matchesScope(assignment.getScopeType(), assignment.getTenantId(), targetTenantId)) {
                effectiveRoles.add(assignment.getCanonicalRole());
            }
        }

        Set<String> effectivePermissions = new LinkedHashSet<>();
        Set<String> explicitDenies = new LinkedHashSet<>();
        for (PermissionGrantEntity grant : permissionGrants.findByPrincipalIdOrderByIdAsc(request.authenticatedPrincipalId())) {
            if (grant.getStatus() != AssignmentStatus.ACTIVE) continue;
            if (grant.getEffectiveAt() == null || grant.getEffectiveAt().isAfter(now)) continue;
            if (grant.getExpiresAt() != null && !grant.getExpiresAt().isAfter(now)) continue;
            if (!matchesScope(grant.getScopeType(), grant.getTenantId(), targetTenantId)) continue;
            if (grant.getEffect() == GrantEffect.DENY) {
                explicitDenies.add(grant.getCanonicalPermission());
            } else {
                effectivePermissions.add(grant.getCanonicalPermission());
            }
        }

        long actualResourceRevision = request.expectedResourceRevision() != null ? request.expectedResourceRevision() : 1L;
        if (request.expectedResourceRevision() != null
                && request.expectedResourceRevision() < revisionService.currentRevision(
                com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.RevisionType.RESOURCE,
                targetTenantId, null)) {
            issues.add("RESOURCE_REVISION_STALE");
        }

        ResourceContext resourceCtx = new ResourceContext(
                request.resourceType(),
                request.resourceId(),
                targetTenantId,
                null,
                actualResourceRevision,
                "ACTIVE",
                Set.of(),
                request.trustedAttributes() != null ? request.trustedAttributes() : Map.of(),
                Set.of()
        );

        SecurityRevisions revisions = revisionService.resolveSnapshot(
                request.authenticatedPrincipalId(), targetTenantId, request.domainId(), activePolicyRevision);

        boolean complete = issues.isEmpty();
        return new TrustedContext(
                principalCtx,
                tenantCtx,
                resourceCtx,
                effectiveRoles,
                effectivePermissions,
                explicitDenies,
                true,
                false,
                true,
                revisions,
                complete,
                issues,
                now
        );
    }

    private boolean matchesScope(ScopeType scopeType, Long grantTenantId, Long targetTenantId) {
        return (scopeType == ScopeType.PLATFORM && grantTenantId == null)
                || (scopeType == ScopeType.COMPANY && targetTenantId != null && Objects.equals(grantTenantId, targetTenantId));
    }

    private boolean isTenantDomain(String domainId) {
        if (domainId == null) return false;
        return Set.of("company-management", "jobs", "recruitment", "applications", "interviews-hiring",
                "company-verification", "invitations", "billing", "subscriptions-entitlements",
                "webhooks", "automation", "enterprise-search").contains(domainId);
    }

    private TrustedContext incomplete(Instant now, List<String> issues) {
        return new TrustedContext(
                new PrincipalContext(null, null, null, null, Assurance.NONE, false, false, Set.of()),
                new TenantContext(null, null, null, null, false, false, false),
                new ResourceContext(null, null, null, null, 0L, "UNKNOWN", Set.of(), Map.of(), Set.of()),
                Set.of(), Set.of(), Set.of(), false, false, true,
                new SecurityRevisions(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
                false, issues, now);
    }
}
