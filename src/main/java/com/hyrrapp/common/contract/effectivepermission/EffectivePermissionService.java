package com.hyrrapp.common.contract.effectivepermission;

import com.hyrrapp.common.contract.accessassignment.PermissionGrantEntity;
import com.hyrrapp.common.contract.accessassignment.PermissionGrantRepository;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentEntity;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentRepository;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.rolehierarchy.RoleHierarchyModels;
import com.hyrrapp.common.contract.rolehierarchy.RoleHierarchyService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.entity.CompanyRolePermission;
import com.hyrrapp.modules.company.repository.CompanyRolePermissionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Clock;
import java.util.*;
import java.util.stream.Collectors;

import static com.hyrrapp.common.contract.effectivepermission.EffectivePermissionModels.*;

@Service
public class EffectivePermissionService {
    private final UserRepository users;
    private final CompanyMemberRepository members;
    private final CompanyRolePermissionRepository companyRolePermissions;
    private final RoleAssignmentRepository roleAssignments;
    private final PermissionGrantRepository permissionGrants;
    private final PermissionRegistryService permissionRegistry;
    private final PermissionIdentifierNormalizer normalizer;
    private final RoleHierarchyService hierarchy;
    private final TenantAuthorizationService tenantAuthorization;
    private final Clock clock;

    @Autowired
    public EffectivePermissionService(UserRepository users, CompanyMemberRepository members,
            CompanyRolePermissionRepository companyRolePermissions, RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants, PermissionRegistryService permissionRegistry,
            PermissionIdentifierNormalizer normalizer, RoleHierarchyService hierarchy,
            TenantAuthorizationService tenantAuthorization) {
        this(users, members, companyRolePermissions, roleAssignments, permissionGrants, permissionRegistry,
                normalizer, hierarchy, tenantAuthorization, Clock.systemUTC());
    }

    EffectivePermissionService(UserRepository users, CompanyMemberRepository members,
            CompanyRolePermissionRepository companyRolePermissions, RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants, PermissionRegistryService permissionRegistry,
            PermissionIdentifierNormalizer normalizer, RoleHierarchyService hierarchy,
            TenantAuthorizationService tenantAuthorization, Clock clock) {
        this.users = users; this.members = members; this.companyRolePermissions = companyRolePermissions;
        this.roleAssignments = roleAssignments; this.permissionGrants = permissionGrants;
        this.permissionRegistry = permissionRegistry; this.normalizer = normalizer; this.hierarchy = hierarchy;
        this.tenantAuthorization = tenantAuthorization; this.clock = Objects.requireNonNull(clock);
    }

    @Transactional(readOnly = true)
    public Resolution resolve(AuthorizationRequest request, UserPrincipal actor) {
        validateRequest(request);
        authorizeSubject(request, actor);
        User principal = users.findById(request.principalId()).orElse(null);
        if (principal == null || !principal.isEnabled() || principal.isDeleted()) {
            return blocked(request, "PRINCIPAL_INELIGIBLE", "Principal does not have an eligible lifecycle state");
        }
        if (request.scopeType() == ScopeType.COMPANY) {
            tenantAuthorization.validateTenantAccess(request.tenantId(), actor);
            if (members.findByCompanyIdAndUserId(request.tenantId(), request.principalId())
                    .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
                return blocked(request, "PRINCIPAL_NOT_TENANT_MEMBER", "Principal has no active membership in the trusted tenant");
            }
        } else if (request.tenantId() != null || !isGlobalAdmin(actor)) {
            return blocked(request, "PLATFORM_CONTEXT_INVALID", "Platform resolution requires a global administrator context");
        }

        Instant evaluatedAt = clock.instant();
        String requested = canonicalPermission(request.permission());
        List<String> failures = new ArrayList<>();
        List<String> directRoles = directRoles(principal, request, evaluatedAt, failures);
        List<String> inheritedRoles = new ArrayList<>();
        List<Contribution> allows = new ArrayList<>();
        List<Contribution> denies = new ArrayList<>();
        Set<String> allRoles = new TreeSet<>(directRoles);
        for (String directRole : directRoles) {
            if (request.scopeType() == ScopeType.COMPANY) {
                try {
                    var result = hierarchy.resolve(request.tenantId(), directRole, actor);
                    result.reachableRoles().forEach(role -> { allRoles.add(role); inheritedRoles.add(role); });
                } catch (RuntimeException ex) {
                    failures.add("ROLE_HIERARCHY_UNAVAILABLE");
                }
            }
        }
        for (String role : allRoles) collectRoleContributions(role, request, requested, allows, failures);
        for (PermissionGrantEntity grant : permissionGrants.findByPrincipalIdOrderByIdAsc(request.principalId())) {
            if (grant.getStatus() != AssignmentStatus.ACTIVE || !applies(grant.getScopeType(), grant.getTenantId(), request)) continue;
            if (grant.getEffectiveAt() == null || grant.getScopeId() != null
                    || (grant.getExpiresAt() != null && !grant.getExpiresAt().isAfter(grant.getEffectiveAt()))) {
                failures.add("INVALID_ASSIGNMENT_STATE");
                continue;
            }
            if (!AssignmentValidity.contains(grant.getEffectiveAt(), grant.getExpiresAt(), evaluatedAt)) continue;
            Contribution contribution = new Contribution("grant:" + grant.getId(), "DIRECT_PERMISSION", "grant:" + grant.getId(), grant.getCanonicalPermission(),
                    grant.getEffect() == com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.GrantEffect.ALLOW ? ContributionEffect.ALLOW : ContributionEffect.DENY,
                    request.scopeType(), grant.getTenantId(), grant.getScopeId(), List.of(), "ACTIVE", "Module 22 direct grant");
            if (matches(grant.getCanonicalPermission(), requested)) (contribution.effect() == ContributionEffect.ALLOW ? allows : denies).add(contribution);
        }
        PermissionRegistryModels.PermissionDefinition definition = permissionDefinition(requested);
        List<String> validated = definition == null ? List.of() : List.of(definition.canonicalId());
        ResolutionStatus status = failures.isEmpty() ? ResolutionStatus.RESOLVED : ResolutionStatus.PARTIAL;
        return new Resolution(request.principalId(), request.tenantId(), request.scopeType(), List.copyOf(directRoles), inheritedRoles.stream().distinct().sorted().toList(),
                sorted(allows), sorted(denies), validated, List.of("Explicit denies have precedence", "Resource and entitlement checks remain separate"), status,
                "UNVERIFIED", List.copyOf(failures));
    }

    @Transactional(readOnly = true)
    public Decision evaluate(AuthorizationRequest request, UserPrincipal actor) {
        Resolution resolution = resolve(request, actor);
        PermissionRegistryModels.PermissionDefinition definition = permissionDefinition(normalizer.normalize(request.permission()));
        boolean candidateAllow = resolution.status() == ResolutionStatus.RESOLVED
                && resolution.denies().isEmpty() && !resolution.allows().isEmpty();
        boolean permissionActive = definition != null && definition.status() == PermissionRegistryModels.Status.REGISTERED;
        // Every currently supported mode is diagnostic. Registration alone is not
        // lifecycle publication, grant authority, resource authorization or entitlement.
        // No diagnostic result may become a production authorization decision.
        CanonicalSecurityContracts.DecisionOutcome enforced = CanonicalSecurityContracts.DecisionOutcome.DENY;
        String reason = !resolution.denies().isEmpty() ? "EXPLICIT_DENY"
                : resolution.status() != ResolutionStatus.RESOLVED ? "RESOLUTION_INCOMPLETE"
                : !permissionActive ? "PERMISSION_NOT_ACTIVE"
                : !candidateAllow ? "NO_VALID_ALLOW_CONTRIBUTION" : "DIAGNOSTIC_ONLY";
        return new Decision(UUID.randomUUID().toString(), enforced,
                candidateAllow ? CanonicalSecurityContracts.DecisionOutcome.ALLOW : CanonicalSecurityContracts.DecisionOutcome.DENY,
                normalizer.normalize(request.permission()), reason, resolution.allows().stream().map(Contribution::contributionId).findFirst().orElse("none"),
                request.scopeType(), request.tenantId(), List.of("Existing resource authorization must also pass", "Existing entitlements are not replaced"),
                resolution.status(), request.correlationId(), clock.instant(), CanonicalSecurityContracts.CURRENT_VERSION,
                null); // A client-supplied decision is not trusted comparison evidence.
    }

    private List<String> directRoles(User principal, AuthorizationRequest request, Instant evaluatedAt, List<String> failures) {
        Set<String> roles = new TreeSet<>();
        if (request.scopeType() == ScopeType.PLATFORM && principal.getRole() != null) roles.add("CORE_SYSTEM:" + principal.getRole().name());
        if (request.scopeType() == ScopeType.COMPANY) {
            members.findByCompanyIdAndUserId(request.tenantId(), principal.getId()).filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .map(CompanyMember::getRole).map(role -> "COMPANY:" + role.name()).ifPresent(roles::add);
        }
        for (RoleAssignmentEntity item : roleAssignments.findByPrincipalIdOrderByIdAsc(principal.getId())) {
            if (item.getStatus() != AssignmentStatus.ACTIVE || !applies(item.getScopeType(), item.getTenantId(), request)) continue;
            if (item.getEffectiveAt() == null || item.getScopeId() != null
                    || (item.getExpiresAt() != null && !item.getExpiresAt().isAfter(item.getEffectiveAt()))) {
                failures.add("INVALID_ASSIGNMENT_STATE");
                continue;
            }
            if (AssignmentValidity.contains(item.getEffectiveAt(), item.getExpiresAt(), evaluatedAt)) roles.add(item.getCanonicalRole());
        }
        return roles.stream().toList();
    }

    private void collectRoleContributions(String role, AuthorizationRequest request, String requested, List<Contribution> allows, List<String> failures) {
        if (!role.startsWith("COMPANY:") || request.scopeType() != ScopeType.COMPANY) return;
        try {
            CompanyRole companyRole = CompanyRole.valueOf(role.substring("COMPANY:".length()));
            Optional<CompanyRolePermission> config = companyRolePermissions.findByCompanyIdAndRole(request.tenantId(), companyRole);
            if (config.isEmpty() || !config.get().isActive()) return;
            for (String raw : Optional.ofNullable(config.get().getPermissions()).orElse("").split(",")) {
                String permission = normalizer.normalize(raw);
                if (permission.isBlank() || !matches(permission, requested)) continue;
                allows.add(new Contribution("role:" + role + ":" + permission, "ROLE_PERMISSION", role, permission, ContributionEffect.ALLOW,
                        ScopeType.COMPANY, request.tenantId(), request.scopeId(), List.of(role), "CANDIDATE", "Existing company role permission mapping"));
            }
        } catch (IllegalArgumentException ex) {
            failures.add("INVALID_ROLE_REFERENCE");
        }
    }

    private boolean matches(String candidate, String requested) {
        String normalized = normalizer.normalize(candidate);
        return normalized.equals(requested) || normalized.equals("permission:" + requested);
    }

    private String canonicalPermission(String permission) {
        if (permission == null || permission.isBlank()) throw new BadRequestException("Permission is required");
        if (!permissionRegistry.validate(permission).valid()) throw new BadRequestException("Permission identifier is invalid");
        return normalizer.normalize(permission);
    }

    private PermissionRegistryModels.PermissionDefinition permissionDefinition(String key) {
        return permissionRegistry.definitions().stream().filter(item -> matches(item.key(), key) || matches(item.canonicalId(), key)).findFirst().orElse(null);
    }

    private boolean applies(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType scope, Long tenantId, AuthorizationRequest request) {
        return (request.scopeType() == ScopeType.PLATFORM && scope == com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM && tenantId == null)
                || (request.scopeType() == ScopeType.COMPANY && scope == com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.COMPANY && Objects.equals(tenantId, request.tenantId()));
    }

    private boolean applies(ScopeType scope, Long tenantId, AuthorizationRequest request) {
        return request.scopeType() == scope && Objects.equals(tenantId, request.tenantId());
    }

    private void authorizeSubject(AuthorizationRequest request, UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
        if (!actor.getId().equals(request.principalId()) && !isGlobalAdmin(actor)) throw new AccessDeniedException("Subject evaluation is restricted");
    }

    private boolean isGlobalAdmin(UserPrincipal actor) {
        return actor != null && actor.getRole() != null && Set.of(Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN).contains(actor.getRole());
    }

    private void validateRequest(AuthorizationRequest request) {
        if (request == null || request.mode() == null || request.scopeType() == null || request.principalId() == null
                || request.permission() == null || request.permission().isBlank() || request.requestId() == null || request.requestId().isBlank()) {
            throw new BadRequestException("Authorization request is incomplete");
        }
        if (!CanonicalSecurityContracts.CURRENT_VERSION.equals(request.contractVersion())) throw new BadRequestException("Unsupported authorization contract version");
        if (request.scopeType() == ScopeType.COMPANY && request.tenantId() == null) throw new BadRequestException("Company authorization requires a tenant");
        if (request.scopeType() == ScopeType.PLATFORM && request.tenantId() != null) throw new BadRequestException("Platform authorization cannot carry a tenant");
        if (request.scopeId() != null && !request.scopeId().isBlank()) throw new BadRequestException("Unsupported scope identifier");
    }

    private Resolution blocked(AuthorizationRequest request, String code, String message) {
        return new Resolution(request.principalId(), request.tenantId(), request.scopeType(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), ResolutionStatus.BLOCKED, "none", List.of(code + ":" + message));
    }

    private List<Contribution> sorted(List<Contribution> contributions) {
        return contributions.stream().sorted(Comparator.comparing(Contribution::contributionId)).toList();
    }
}
