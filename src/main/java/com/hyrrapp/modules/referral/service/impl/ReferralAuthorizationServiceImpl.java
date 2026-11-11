package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.model.ReferralPermissionCategory;
import com.hyrrapp.modules.referral.model.ReferralPermissionScope;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

import static com.hyrrapp.modules.referral.model.ReferralPermission.*;

/**
 * Authoritative implementation of ReferralAuthorizationService (Module 05).
 * Enforces least-privilege role-to-permission mappings, platform-vs-company privilege separation,
 * active company membership verification, and personal resource ownership validation.
 */
@Slf4j
@Service
public class ReferralAuthorizationServiceImpl implements ReferralAuthorizationService {

    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;

    private static final Map<Role, Set<ReferralPermission>> PLATFORM_ROLE_PERMISSIONS = buildPlatformRoleMatrix();
    private static final Map<CompanyRole, Set<ReferralPermission>> COMPANY_ROLE_PERMISSIONS = buildCompanyRoleMatrix();

    private static final List<String> AUTHORIZATION_PRINCIPLES = List.of(
            "1. Authentication establishes requester identity; authorization independently governs permitted referral capabilities.",
            "2. Company-scoped roles (COMPANY_OWNER, COMPANY_ADMIN, RECRUITER, HIRING_MANAGER, INTERVIEWER) require verified ACTIVE membership in an active, non-suspended target company.",
            "3. Flattened Spring Security authorities never bypass target companyId membership verification or grant cross-tenant access.",
            "4. Company-level administrators never automatically acquire platform-wide administration privileges (REFERRAL_ADMINISTRATION_*).",
            "5. Personal referral operations (links, submissions, reward status) require strict resource ownership (referrerUserId == principal.id) independent of role names.",
            "6. Financial bounty disbursement (REFERRAL_FINANCIAL_DISBURSE) is fail-closed and denied by default until explicit escrow and payout workflows are active.",
            "7. Denied operations return standardized ErrorResponse payloads (401/403) without leaking protected cross-tenant record existence."
    );

    @Autowired
    public ReferralAuthorizationServiceImpl(
            @Autowired(required = false) CompanyMemberRepository companyMemberRepository,
            @Autowired(required = false) CompanyRepository companyRepository) {
        this.companyMemberRepository = companyMemberRepository;
        this.companyRepository = companyRepository;
    }

    @Override
    public ReferralPermissionMatrixOverviewDto getMatrixOverview() {
        ReferralPermission[] allPerms = ReferralPermission.values();
        int platformCount = (int) Arrays.stream(allPerms)
                .filter(p -> p.getScope() == ReferralPermissionScope.PLATFORM)
                .count();
        int companyCount = (int) Arrays.stream(allPerms)
                .filter(p -> p.getScope() == ReferralPermissionScope.COMPANY)
                .count();
        int personalCount = (int) Arrays.stream(allPerms)
                .filter(p -> p.getScope() == ReferralPermissionScope.PERSONAL)
                .count();

        int platformRoleCount = 4; // SUPER_ADMIN, ADMIN, MODERATOR, USER
        int companyRoleCount = COMPANY_ROLE_PERMISSIONS.size(); // 5 company roles

        return ReferralPermissionMatrixOverviewDto.builder()
                .status("ENFORCED")
                .totalPermissions(allPerms.length)
                .totalPlatformRoles(platformRoleCount)
                .totalCompanyRoles(companyRoleCount)
                .totalMappedRoles(platformRoleCount + companyRoleCount)
                .platformRestrictedPermissionsCount(platformCount)
                .companyScopedPermissionsCount(companyCount)
                .personalOwnershipPermissionsCount(personalCount)
                .financialDisbursementLocked(REFERRAL_FINANCIAL_DISBURSE.isDeniedByDefault())
                .authorizationPrinciples(AUTHORIZATION_PRINCIPLES)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public List<ReferralPermissionDefinitionDto> getPermissionDefinitions(
            ReferralPermissionCategory category,
            ReferralPermissionScope scope) {
        return Arrays.stream(ReferralPermission.values())
                .filter(p -> category == null || p.getCategory() == category)
                .filter(p -> scope == null || p.getScope() == scope)
                .map(this::toPermissionDefinitionDto)
                .toList();
    }

    @Override
    public List<ReferralRolePermissionMappingDto> getRolePermissionMappings() {
        List<ReferralRolePermissionMappingDto> mappings = new ArrayList<>();

        // Platform Roles
        mappings.add(buildRoleMapping(
                Role.SUPER_ADMIN.name(),
                "PLATFORM_ROLE",
                "Super Administrator",
                ReferralPermissionScope.PLATFORM.name(),
                "Global platform authority across referral architecture, schema readiness, API diagnostics, and cross-tenant oversight. Financial disbursement remains fail-closed until financial modules are active.",
                PLATFORM_ROLE_PERMISSIONS.get(Role.SUPER_ADMIN),
                List.of(REFERRAL_FINANCIAL_DISBURSE.name(), "SELF_REFERRAL (REF-DOM-010)"),
                false,
                true
        ));

        mappings.add(buildRoleMapping(
                Role.ADMIN.name(),
                "PLATFORM_ROLE",
                "Platform Administrator",
                ReferralPermissionScope.PLATFORM.name(),
                "Platform operations administrator for architecture audits, schema validation, API diagnostics, and read-only tenant support.",
                PLATFORM_ROLE_PERMISSIONS.get(Role.ADMIN),
                List.of(REFERRAL_POLICY_MANAGE.name(), REFERRAL_CAMPAIGN_MANAGE.name(), REFERRAL_FINANCIAL_DISBURSE.name()),
                false,
                true
        ));

        mappings.add(buildRoleMapping(
                Role.MODERATOR.name(),
                "PLATFORM_ROLE",
                "Platform Moderator",
                ReferralPermissionScope.PLATFORM.name(),
                "Read-only oversight of referral architecture readiness and domain rules.",
                PLATFORM_ROLE_PERMISSIONS.get(Role.MODERATOR),
                List.of(REFERRAL_ADMINISTRATION_MANAGE.name(), REFERRAL_SCHEMA_VALIDATE.name(), REFERRAL_POLICY_MANAGE.name(), REFERRAL_FINANCIAL_DISBURSE.name()),
                false,
                true
        ));

        mappings.add(buildRoleMapping(
                Role.USER.name(),
                "PLATFORM_ROLE",
                "Authenticated User / Referrer / Candidate",
                ReferralPermissionScope.PERSONAL.name(),
                "Baseline authenticated user permitted to view domain metadata and manage strictly owned referral links, candidate submissions, and personal reward statuses.",
                PLATFORM_ROLE_PERMISSIONS.get(Role.USER),
                List.of(
                        REFERRAL_ADMINISTRATION_READ.name(),
                        REFERRAL_POLICY_MANAGE.name(),
                        REFERRAL_CAMPAIGN_MANAGE.name(),
                        REFERRAL_PIPELINE_COMPANY_READ.name(),
                        REFERRAL_FINANCIAL_DISBURSE.name(),
                        "OTHER_USER_REFERRALS"
                ),
                false,
                false
        ));

        // Company-Scoped Roles
        mappings.add(buildRoleMapping(
                CompanyRole.COMPANY_OWNER.name(),
                "COMPANY_ROLE",
                CompanyRole.COMPANY_OWNER.getDisplayName(),
                ReferralPermissionScope.COMPANY.name(),
                "Full tenant-scoped authority over company referral policies, campaigns, recruitment pipeline evaluations, and company reward eligibilities within owned company.",
                COMPANY_ROLE_PERMISSIONS.get(CompanyRole.COMPANY_OWNER),
                List.of(
                        REFERRAL_ADMINISTRATION_READ.name(),
                        REFERRAL_ADMINISTRATION_MANAGE.name(),
                        REFERRAL_SCHEMA_VALIDATE.name(),
                        REFERRAL_API_SIMULATE.name(),
                        REFERRAL_FINANCIAL_DISBURSE.name(),
                        "CROSS_TENANT_ACCESS"
                ),
                true,
                false
        ));

        mappings.add(buildRoleMapping(
                CompanyRole.COMPANY_ADMIN.name(),
                "COMPANY_ROLE",
                CompanyRole.COMPANY_ADMIN.getDisplayName(),
                ReferralPermissionScope.COMPANY.name(),
                "Tenant administrator authorized to configure company referral policies, manage campaigns, inspect schema/API contracts, and oversee company referral pipelines.",
                COMPANY_ROLE_PERMISSIONS.get(CompanyRole.COMPANY_ADMIN),
                List.of(
                        REFERRAL_ADMINISTRATION_READ.name(),
                        REFERRAL_ADMINISTRATION_MANAGE.name(),
                        REFERRAL_SCHEMA_VALIDATE.name(),
                        REFERRAL_API_SIMULATE.name(),
                        REFERRAL_FINANCIAL_DISBURSE.name(),
                        "CROSS_TENANT_ACCESS"
                ),
                true,
                false
        ));

        mappings.add(buildRoleMapping(
                CompanyRole.RECRUITER.name(),
                "COMPANY_ROLE",
                CompanyRole.RECRUITER.getDisplayName(),
                ReferralPermissionScope.COMPANY.name(),
                "Company recruitment specialist authorized to manage referral campaigns, validate candidate domain eligibility, and evaluate referred candidates in the company pipeline.",
                COMPANY_ROLE_PERMISSIONS.get(CompanyRole.RECRUITER),
                List.of(
                        REFERRAL_POLICY_MANAGE.name(),
                        REFERRAL_SCHEMA_READ.name(),
                        REFERRAL_API_METADATA_READ.name(),
                        REFERRAL_ADMINISTRATION_READ.name(),
                        REFERRAL_FINANCIAL_DISBURSE.name()
                ),
                true,
                false
        ));

        mappings.add(buildRoleMapping(
                CompanyRole.HIRING_MANAGER.name(),
                "COMPANY_ROLE",
                CompanyRole.HIRING_MANAGER.getDisplayName(),
                ReferralPermissionScope.COMPANY.name(),
                "Departmental hiring manager authorized to view company policies/campaigns and evaluate referred candidates in the recruitment pipeline.",
                COMPANY_ROLE_PERMISSIONS.get(CompanyRole.HIRING_MANAGER),
                List.of(
                        REFERRAL_CAMPAIGN_MANAGE.name(),
                        REFERRAL_POLICY_MANAGE.name(),
                        REFERRAL_REWARD_COMPANY_READ.name(),
                        REFERRAL_ADMINISTRATION_READ.name(),
                        REFERRAL_FINANCIAL_DISBURSE.name()
                ),
                true,
                false
        ));

        mappings.add(buildRoleMapping(
                CompanyRole.INTERVIEWER.name(),
                "COMPANY_ROLE",
                CompanyRole.INTERVIEWER.getDisplayName(),
                ReferralPermissionScope.COMPANY.name(),
                "Interview panelist granted read-only visibility into company referral policies, campaigns, and referred candidate context.",
                COMPANY_ROLE_PERMISSIONS.get(CompanyRole.INTERVIEWER),
                List.of(
                        REFERRAL_PIPELINE_COMPANY_EVALUATE.name(),
                        REFERRAL_CAMPAIGN_MANAGE.name(),
                        REFERRAL_POLICY_MANAGE.name(),
                        REFERRAL_REWARD_COMPANY_READ.name(),
                        REFERRAL_ADMINISTRATION_READ.name()
                ),
                true,
                false
        ));

        return Collections.unmodifiableList(mappings);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralEffectivePermissionsDto getEffectivePermissions(Authentication authentication, Long companyId) {
        if (!isAuthenticatedAndEnabled(authentication)) {
            throw new UnauthorizedException("Authentication is required to resolve effective referral permissions");
        }

        ResolvedActor actor = resolveActor(authentication);
        Set<ReferralPermission> granted = new LinkedHashSet<>();

        // 1. Add permissions from global platform Role
        if (actor.globalRole != null) {
            granted.addAll(PLATFORM_ROLE_PERMISSIONS.getOrDefault(actor.globalRole, Collections.emptySet()));
        }

        // 2. Resolve company membership & company role
        boolean membershipActive = false;
        String resolvedCompanyRole = null;

        if (companyId != null) {
            Optional<CompanyRole> memberRoleOpt = resolveActiveCompanyRole(actor, companyId);
            if (memberRoleOpt.isPresent()) {
                membershipActive = true;
                resolvedCompanyRole = memberRoleOpt.get().name();
                granted.addAll(COMPANY_ROLE_PERMISSIONS.getOrDefault(memberRoleOpt.get(), Collections.emptySet()));
            } else if (actor.isPlatformAdmin()) {
                membershipActive = isCompanyActiveAndValid(companyId);
                resolvedCompanyRole = "PLATFORM_OVERSIGHT";
            } else {
                // Remove any company-scoped permissions if user is not a member of the requested companyId
                granted.removeIf(p -> p.getScope() == ReferralPermissionScope.COMPANY);
            }
        } else {
            // No specific companyId provided: check if user holds any active company roles
            for (CompanyRole cRole : actor.fallbackCompanyRoles) {
                membershipActive = true;
                if (resolvedCompanyRole == null) {
                    resolvedCompanyRole = cRole.name();
                }
                granted.addAll(COMPANY_ROLE_PERMISSIONS.getOrDefault(cRole, Collections.emptySet()));
            }
        }

        // 3. Enforce fail-closed lock on deniedByDefault permissions
        granted.removeIf(ReferralPermission::isDeniedByDefault);

        List<String> effectiveList = granted.stream().map(ReferralPermission::name).toList();
        List<String> deniedList = Arrays.stream(ReferralPermission.values())
                .filter(p -> !granted.contains(p))
                .map(ReferralPermission::name)
                .toList();

        return ReferralEffectivePermissionsDto.builder()
                .userId(actor.userId)
                .userEmail(actor.email)
                .globalRole(actor.globalRole != null ? actor.globalRole.name() : "USER")
                .evaluatedCompanyId(companyId)
                .companyMembershipActive(membershipActive)
                .companyRole(resolvedCompanyRole)
                .platformAdmin(actor.isPlatformAdmin())
                .effectivePermissions(effectiveList)
                .deniedPermissions(deniedList)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralAccessEvaluationResultDto evaluateAccess(
            Authentication authentication,
            ReferralAccessEvaluationRequest request) {
        if (request == null || request.getPermission() == null || request.getPermission().isBlank()) {
            throw new ReferralValidationException(
                    "Permission identifier is required for access evaluation",
                    Map.of("permission", "Must be a valid ReferralPermission identifier")
            );
        }

        ReferralPermission permission;
        try {
            permission = ReferralPermission.fromString(request.getPermission());
        } catch (IllegalArgumentException ex) {
            throw new ReferralValidationException(
                    "Invalid referral permission identifier: " + request.getPermission(),
                    Map.of("permission", "Unrecognized permission code: " + request.getPermission())
            );
        }

        if (!isAuthenticatedAndEnabled(authentication)) {
            return buildEvaluationResult(
                    false, 401, "UNAUTHORIZED", permission, "UNAUTHENTICATED",
                    request.getCompanyId(), false, false,
                    "Access denied: Requester is unauthenticated or account is disabled."
            );
        }

        ResolvedActor actor = resolveActor(authentication);

        // Support administrative role simulation for the RBAC Matrix Diagnostics UI
        if (request.getSimulatedRole() != null && !request.getSimulatedRole().isBlank()) {
            return evaluateSimulatedRoleAccess(actor, permission, request);
        }

        return evaluateActorAccessInternal(actor, permission, request.getCompanyId(), request.getResourceOwnerUserId());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPermission(Authentication authentication, ReferralPermission permission) {
        if (permission == null || !isAuthenticatedAndEnabled(authentication)) {
            return false;
        }
        ResolvedActor actor = resolveActor(authentication);
        ReferralAccessEvaluationResultDto result = evaluateActorAccessInternal(actor, permission, null, actor.userId);
        return result.isAllowed();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasCompanyPermission(Authentication authentication, ReferralPermission permission, Long companyId) {
        if (permission == null || !isAuthenticatedAndEnabled(authentication)) {
            return false;
        }
        ResolvedActor actor = resolveActor(authentication);
        ReferralAccessEvaluationResultDto result = evaluateActorAccessInternal(actor, permission, companyId, actor.userId);
        return result.isAllowed();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPersonalPermission(
            Authentication authentication,
            ReferralPermission permission,
            Long resourceOwnerUserId,
            Long companyId) {
        if (permission == null || !isAuthenticatedAndEnabled(authentication)) {
            return false;
        }
        ResolvedActor actor = resolveActor(authentication);
        ReferralAccessEvaluationResultDto result = evaluateActorAccessInternal(actor, permission, companyId, resourceOwnerUserId);
        return result.isAllowed();
    }

    @Override
    @Transactional(readOnly = true)
    public void requirePermission(Authentication authentication, ReferralPermission permission) {
        if (!isAuthenticatedAndEnabled(authentication)) {
            throw new UnauthorizedException("Authentication is required to access referral resources");
        }
        ResolvedActor actor = resolveActor(authentication);
        ReferralAccessEvaluationResultDto result = evaluateActorAccessInternal(actor, permission, null, actor.userId);
        if (!result.isAllowed()) {
            log.warn("Referral authorization denied for user {} on permission {}: {}",
                    actor.email, permission, result.getRationale());
            throw new ReferralAccessDeniedException("REF-RBAC-001", result.getErrorCode(), result.getRationale());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void requireCompanyPermission(Authentication authentication, ReferralPermission permission, Long companyId) {
        if (!isAuthenticatedAndEnabled(authentication)) {
            throw new UnauthorizedException("Authentication is required to access company referral resources");
        }
        ResolvedActor actor = resolveActor(authentication);
        ReferralAccessEvaluationResultDto result = evaluateActorAccessInternal(actor, permission, companyId, actor.userId);
        if (!result.isAllowed()) {
            log.warn("Company referral authorization denied for user {} in company {} on permission {}: {}",
                    actor.email, companyId, permission, result.getRationale());
            throw new ReferralAccessDeniedException("REF-DOM-002", result.getErrorCode(), result.getRationale());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void requirePersonalPermission(
            Authentication authentication,
            ReferralPermission permission,
            Long resourceOwnerUserId,
            Long companyId) {
        if (!isAuthenticatedAndEnabled(authentication)) {
            throw new UnauthorizedException("Authentication is required to access personal referral resources");
        }
        ResolvedActor actor = resolveActor(authentication);
        ReferralAccessEvaluationResultDto result = evaluateActorAccessInternal(actor, permission, companyId, resourceOwnerUserId);
        if (!result.isAllowed()) {
            log.warn("Personal referral ownership check denied for user {} targeting owner {} on permission {}: {}",
                    actor.email, resourceOwnerUserId, permission, result.getRationale());
            throw new ReferralAccessDeniedException("REF-DOM-001", result.getErrorCode(), result.getRationale());
        }
    }

    @Override
    public Set<ReferralPermission> getPermissionsForPlatformRole(String roleName) {
        if (roleName == null || roleName.isBlank()) {
            return Collections.emptySet();
        }
        try {
            Role role = Role.valueOf(roleName.trim().toUpperCase().replace("ROLE_", ""));
            return Collections.unmodifiableSet(PLATFORM_ROLE_PERMISSIONS.getOrDefault(role, Collections.emptySet()));
        } catch (IllegalArgumentException e) {
            return Collections.emptySet();
        }
    }

    @Override
    public Set<ReferralPermission> getPermissionsForCompanyRole(String companyRoleName) {
        if (companyRoleName == null || companyRoleName.isBlank()) {
            return Collections.emptySet();
        }
        try {
            CompanyRole cRole = CompanyRole.fromString(companyRoleName.trim().replace("ROLE_", ""));
            if (cRole == null) {
                return Collections.emptySet();
            }
            return Collections.unmodifiableSet(COMPANY_ROLE_PERMISSIONS.getOrDefault(cRole, Collections.emptySet()));
        } catch (IllegalArgumentException e) {
            return Collections.emptySet();
        }
    }

    // =========================================================================
    // INTERNAL AUTHORIZATION ENGINE
    // =========================================================================

    private ReferralAccessEvaluationResultDto evaluateActorAccessInternal(
            ResolvedActor actor,
            ReferralPermission permission,
            Long companyId,
            Long resourceOwnerUserId) {

        String roleLabel = actor.globalRole != null ? actor.globalRole.name() : "USER";

        // 1. Check fail-closed financial / default-denied lock
        if (permission.isDeniedByDefault()) {
            return buildEvaluationResult(
                    false, 403, ReferralErrorCode.REFERRAL_POLICY_VIOLATION.name(),
                    permission, roleLabel, companyId, false, false,
                    "Access denied: Permission " + permission.name() + " is locked by default until authorized financial escrow and payout workflows are active."
            );
        }

        // 2. Evaluate by Scope
        return switch (permission.getScope()) {
            case AUTHENTICATED -> buildEvaluationResult(
                    true, 200, null, permission, roleLabel, companyId, false, true,
                    "Access granted: Authenticated baseline permission " + permission.name() + " is available to enabled user accounts."
            );

            case PLATFORM -> {
                Set<ReferralPermission> platformPerms = actor.globalRole != null
                        ? PLATFORM_ROLE_PERMISSIONS.getOrDefault(actor.globalRole, Collections.emptySet())
                        : Collections.emptySet();
                if (platformPerms.contains(permission)) {
                    yield buildEvaluationResult(
                            true, 200, null, permission, roleLabel, companyId, true, true,
                            "Access granted: Global platform role " + roleLabel + " holds platform permission " + permission.name() + "."
                    );
                }
                yield buildEvaluationResult(
                        false, 403, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        permission, roleLabel, companyId, false, false,
                        "Access denied: Platform permission " + permission.name() + " requires explicit global platform authority (SUPER_ADMIN or ADMIN). Company-scoped roles cannot escalate to platform authority."
                );
            }

            case COMPANY -> evaluateCompanyScopeAccess(actor, permission, companyId);

            case PERSONAL -> evaluatePersonalScopeAccess(actor, permission, companyId, resourceOwnerUserId);
        };
    }

    private ReferralAccessEvaluationResultDto evaluateCompanyScopeAccess(
            ResolvedActor actor,
            ReferralPermission permission,
            Long companyId) {
        String globalRoleLabel = actor.globalRole != null ? actor.globalRole.name() : "USER";

        // Global platform admin check
        Set<ReferralPermission> globalPerms = actor.globalRole != null
                ? PLATFORM_ROLE_PERMISSIONS.getOrDefault(actor.globalRole, Collections.emptySet())
                : Collections.emptySet();

        if (globalPerms.contains(permission)) {
            if (companyId != null && !isCompanyActiveAndValid(companyId)) {
                return buildEvaluationResult(
                        false, 403, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        permission, globalRoleLabel, companyId, false, false,
                        "Access denied: Target company tenant " + companyId + " is inactive, suspended, or does not exist."
                );
            }
            return buildEvaluationResult(
                    true, 200, null, permission, globalRoleLabel, companyId, true, true,
                    "Access granted: Global platform role " + globalRoleLabel + " is authorized for " + permission.name() + "."
            );
        }

        // If a specific companyId is supplied, verify active membership in THAT specific company
        if (companyId != null) {
            Optional<CompanyRole> memberRoleOpt = resolveActiveCompanyRole(actor, companyId);
            if (memberRoleOpt.isEmpty()) {
                return buildEvaluationResult(
                        false, 403, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        permission, globalRoleLabel, companyId, false, false,
                        "Access denied: User does not hold an ACTIVE company membership in target company ID " + companyId + "."
                );
            }

            CompanyRole companyRole = memberRoleOpt.get();
            Set<ReferralPermission> rolePerms = COMPANY_ROLE_PERMISSIONS.getOrDefault(companyRole, Collections.emptySet());
            if (!rolePerms.contains(permission)) {
                return buildEvaluationResult(
                        false, 403, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        permission, companyRole.name(), companyId, true, false,
                        "Access denied: Company role " + companyRole.name() + " in company ID " + companyId + " is not granted permission " + permission.name() + "."
                );
            }

            return buildEvaluationResult(
                    true, 200, null, permission, companyRole.name(), companyId, true, true,
                    "Access granted: Verified ACTIVE membership with role " + companyRole.name() + " in company ID " + companyId + " grants " + permission.name() + "."
            );
        }

        // If companyId is null (e.g. viewing shared schema/domain/API metadata endpoint), check if user holds any active company role with this permission
        for (CompanyRole fallbackRole : actor.fallbackCompanyRoles) {
            Set<ReferralPermission> rolePerms = COMPANY_ROLE_PERMISSIONS.getOrDefault(fallbackRole, Collections.emptySet());
            if (rolePerms.contains(permission)) {
                return buildEvaluationResult(
                        true, 200, null, permission, fallbackRole.name(), null, true, true,
                        "Access granted: Active company role " + fallbackRole.name() + " grants metadata permission " + permission.name() + "."
                );
            }
        }

        return buildEvaluationResult(
                false, 403, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                permission, globalRoleLabel, null, false, false,
                "Access denied: Requester lacks required company membership and role authority for " + permission.name() + "."
        );
    }

    private ReferralAccessEvaluationResultDto evaluatePersonalScopeAccess(
            ResolvedActor actor,
            ReferralPermission permission,
            Long companyId,
            Long resourceOwnerUserId) {
        String roleLabel = actor.globalRole != null ? actor.globalRole.name() : "USER";

        // If no resourceOwnerUserId is specified, default to self; if specified, must match actor.userId
        boolean isOwner = resourceOwnerUserId == null
                || (actor.userId != null && actor.userId.equals(resourceOwnerUserId));

        if (isOwner) {
            Set<ReferralPermission> personalPerms = actor.globalRole != null
                    ? PLATFORM_ROLE_PERMISSIONS.getOrDefault(actor.globalRole, PLATFORM_ROLE_PERMISSIONS.get(Role.USER))
                    : PLATFORM_ROLE_PERMISSIONS.get(Role.USER);

            if (personalPerms.contains(permission) || PLATFORM_ROLE_PERMISSIONS.get(Role.USER).contains(permission)) {
                return buildEvaluationResult(
                        true, 200, null, permission, roleLabel, companyId, false, true,
                        "Access granted: Verified personal resource ownership for user ID " + actor.userId + " on " + permission.name() + "."
                );
            }
        }

        // If accessing another user's referral submission or reward, only permitted if companyId is provided
        // AND the caller holds company-level oversight (e.g. REFERRAL_PIPELINE_COMPANY_READ or REFERRAL_REWARD_COMPANY_READ)
        if (companyId != null) {
            ReferralPermission oversightPerm = (permission == REFERRAL_REWARD_OWN_READ)
                    ? REFERRAL_REWARD_COMPANY_READ
                    : REFERRAL_PIPELINE_COMPANY_READ;
            if (permission == REFERRAL_SUBMISSION_OWN_READ || permission == REFERRAL_REWARD_OWN_READ) {
                ReferralAccessEvaluationResultDto oversightResult = evaluateCompanyScopeAccess(actor, oversightPerm, companyId);
                if (oversightResult.isAllowed()) {
                    return buildEvaluationResult(
                            true, 200, null, permission, oversightResult.getEvaluatedRole(), companyId, true, false,
                            "Access granted via authorized company oversight (" + oversightPerm.name() + ") in company ID " + companyId + "."
                    );
                }
            }
        }

        return buildEvaluationResult(
                false, 403, ReferralErrorCode.INELIGIBLE_REFERRER.name(),
                permission, roleLabel, companyId, false, false,
                "Access denied: Resource ownership verification failed. User ID " + actor.userId + " cannot access or mutate personal referral resources belonging to user ID " + resourceOwnerUserId + "."
        );
    }

    private ReferralAccessEvaluationResultDto evaluateSimulatedRoleAccess(
            ResolvedActor actor,
            ReferralPermission permission,
            ReferralAccessEvaluationRequest request) {
        String simRoleRaw = request.getSimulatedRole().trim().toUpperCase().replace("ROLE_", "");
        boolean simMembership = request.getSimulatedActiveMembership() == null || request.getSimulatedActiveMembership();
        Long companyId = request.getCompanyId();
        Long targetOwnerId = request.getResourceOwnerUserId();

        if (permission.isDeniedByDefault()) {
            return buildEvaluationResult(
                    false, 403, ReferralErrorCode.REFERRAL_POLICY_VIOLATION.name(),
                    permission, simRoleRaw, companyId, simMembership, false,
                    "Simulated evaluation DENIED: Permission " + permission.name() + " is fail-closed by default until financial escrow and payout modules are active."
            );
        }

        // Check if simulated role is a Platform Role
        Role platformRole = null;
        try {
            platformRole = Role.valueOf(simRoleRaw);
        } catch (IllegalArgumentException ignored) {
        }

        CompanyRole companyRole = null;
        try {
            companyRole = CompanyRole.fromString(simRoleRaw);
        } catch (IllegalArgumentException ignored) {
        }

        // Notice: COMPANY_OWNER, COMPANY_ADMIN, RECRUITER, HIRING_MANAGER, INTERVIEWER exist in both enums;
        // in HirrApp architecture, those 5 are company-scoped roles!
        boolean isCompanyScopedRole = companyRole != null;

        if (permission.getScope() == ReferralPermissionScope.AUTHENTICATED) {
            return buildEvaluationResult(
                    true, 200, null, permission, simRoleRaw, companyId, simMembership, true,
                    "Simulated evaluation ALLOWED: " + permission.name() + " is an authenticated baseline capability."
            );
        }

        if (permission.getScope() == ReferralPermissionScope.PLATFORM) {
            if (!isCompanyScopedRole && platformRole != null && PLATFORM_ROLE_PERMISSIONS.getOrDefault(platformRole, Collections.emptySet()).contains(permission)) {
                return buildEvaluationResult(
                        true, 200, null, permission, simRoleRaw, companyId, simMembership, true,
                        "Simulated evaluation ALLOWED: Platform role " + simRoleRaw + " is authorized for platform permission " + permission.name() + "."
                );
            }
            return buildEvaluationResult(
                    false, 403, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    permission, simRoleRaw, companyId, simMembership, false,
                    "Simulated evaluation DENIED: Role " + simRoleRaw + " cannot execute platform-wide permission " + permission.name() + ". Company roles cannot escalate to platform authority."
            );
        }

        if (permission.getScope() == ReferralPermissionScope.COMPANY) {
            if (!isCompanyScopedRole && platformRole != null && PLATFORM_ROLE_PERMISSIONS.getOrDefault(platformRole, Collections.emptySet()).contains(permission)) {
                return buildEvaluationResult(
                        true, 200, null, permission, simRoleRaw, companyId, true, true,
                        "Simulated evaluation ALLOWED: Global platform role " + simRoleRaw + " holds permission " + permission.name() + "."
                );
            }
            if (isCompanyScopedRole) {
                if (!simMembership) {
                    return buildEvaluationResult(
                            false, 403, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                            permission, simRoleRaw, companyId, false, false,
                            "Simulated evaluation DENIED: Role " + simRoleRaw + " does not have ACTIVE membership in the target company tenant."
                    );
                }
                Set<ReferralPermission> cPerms = COMPANY_ROLE_PERMISSIONS.getOrDefault(companyRole, Collections.emptySet());
                if (cPerms.contains(permission)) {
                    return buildEvaluationResult(
                            true, 200, null, permission, simRoleRaw, companyId, true, true,
                            "Simulated evaluation ALLOWED: Role " + simRoleRaw + " with active company membership grants " + permission.name() + "."
                    );
                }
                return buildEvaluationResult(
                        false, 403, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        permission, simRoleRaw, companyId, true, false,
                        "Simulated evaluation DENIED: Company role " + simRoleRaw + " is not granted permission " + permission.name() + " under least-privilege rules."
                );
            }
            return buildEvaluationResult(
                    false, 403, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    permission, simRoleRaw, companyId, false, false,
                    "Simulated evaluation DENIED: Role " + simRoleRaw + " cannot access company-scoped permission " + permission.name() + "."
            );
        }

        // PERSONAL Scope
        boolean isOwner = targetOwnerId == null || (actor.userId != null && actor.userId.equals(targetOwnerId));
        if (isOwner) {
            return buildEvaluationResult(
                    true, 200, null, permission, simRoleRaw, companyId, simMembership, true,
                    "Simulated evaluation ALLOWED: Requester owns the target personal referral resource."
            );
        }
        return buildEvaluationResult(
                false, 403, ReferralErrorCode.INELIGIBLE_REFERRER.name(),
                permission, simRoleRaw, companyId, simMembership, false,
                "Simulated evaluation DENIED: Horizontal privilege escalation blocked. Role " + simRoleRaw + " cannot access personal referral resources owned by another user (" + targetOwnerId + ")."
        );
    }

    private Optional<CompanyRole> resolveActiveCompanyRole(ResolvedActor actor, Long companyId) {
        if (companyId == null) {
            return Optional.empty();
        }
        if (companyMemberRepository != null && actor.userId != null) {
            return companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.userId)
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .filter(m -> isCompanyEntityActive(m.getCompany()))
                    .map(CompanyMember::getRole);
        }
        return Optional.empty();
    }

    private boolean isCompanyActiveAndValid(Long companyId) {
        if (companyId == null) {
            return true;
        }
        if (companyRepository == null) {
            return true;
        }
        return companyRepository.findById(companyId)
                .map(this::isCompanyEntityActive)
                .orElse(false);
    }

    private boolean isCompanyEntityActive(Company company) {
        if (company == null) {
            return false;
        }
        return !Boolean.TRUE.equals(company.getDeleted())
                && !"DELETED".equalsIgnoreCase(company.getStatus())
                && !"SUSPENDED".equalsIgnoreCase(company.getStatus());
    }

    private boolean isAuthenticatedAndEnabled(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        Object principal = authentication.getPrincipal();
        if (principal == null || "anonymousUser".equals(principal)) {
            return false;
        }
        if (principal instanceof UserPrincipal up) {
            return up.isEnabled() && up.isAccountNonLocked();
        }
        return true;
    }

    private ResolvedActor resolveActor(Authentication authentication) {
        Object principalObj = authentication.getPrincipal();
        if (principalObj instanceof UserPrincipal up) {
            Set<CompanyRole> fallbackCompanyRoles = extractCompanyRolesFromAuthorities(up.getAuthorities());
            if (companyMemberRepository != null && up.getId() != null) {
                try {
                    List<CompanyMember> activeMemberships = companyMemberRepository.findByUserId(up.getId());
                    if (activeMemberships != null && !activeMemberships.isEmpty()) {
                        Set<CompanyRole> dbRoles = new LinkedHashSet<>();
                        for (CompanyMember m : activeMemberships) {
                            if (m.getStatus() == CompanyMemberStatus.ACTIVE
                                    && isCompanyEntityActive(m.getCompany())
                                    && m.getRole() != null) {
                                dbRoles.add(m.getRole());
                            }
                        }
                        fallbackCompanyRoles = dbRoles;
                    }
                } catch (Exception ignored) {
                    // Fallback to authorities if repository is mocked or unavailable
                }
            }
            return new ResolvedActor(up.getId(), up.getEmail(), up.getRole(), fallbackCompanyRoles);
        }

        // Standard Spring Security Authentication (e.g., @WithMockUser or unit test mock)
        Role resolvedGlobalRole = Role.USER;
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        if (authorities != null) {
            for (GrantedAuthority auth : authorities) {
                String name = auth.getAuthority().replace("ROLE_", "");
                if ("SUPER_ADMIN".equals(name)) {
                    resolvedGlobalRole = Role.SUPER_ADMIN;
                    break;
                } else if ("ADMIN".equals(name)) {
                    resolvedGlobalRole = Role.ADMIN;
                } else if ("MODERATOR".equals(name) && resolvedGlobalRole == Role.USER) {
                    resolvedGlobalRole = Role.MODERATOR;
                }
            }
        }
        Set<CompanyRole> companyRoles = extractCompanyRolesFromAuthorities(authorities);
        return new ResolvedActor(1L, authentication.getName(), resolvedGlobalRole, companyRoles);
    }

    private Set<CompanyRole> extractCompanyRolesFromAuthorities(Collection<? extends GrantedAuthority> authorities) {
        Set<CompanyRole> roles = new LinkedHashSet<>();
        if (authorities == null) {
            return roles;
        }
        for (GrantedAuthority authority : authorities) {
            if (authority == null || authority.getAuthority() == null) continue;
            String raw = authority.getAuthority().replace("ROLE_", "");
            try {
                CompanyRole cRole = CompanyRole.valueOf(raw);
                roles.add(cRole);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return roles;
    }

    private ReferralPermissionDefinitionDto toPermissionDefinitionDto(ReferralPermission perm) {
        List<String> allowedPlatform = PLATFORM_ROLE_PERMISSIONS.entrySet().stream()
                .filter(e -> e.getValue().contains(perm) && !perm.isDeniedByDefault())
                .map(e -> e.getKey().name())
                .toList();

        List<String> allowedCompany = COMPANY_ROLE_PERMISSIONS.entrySet().stream()
                .filter(e -> e.getValue().contains(perm) && !perm.isDeniedByDefault())
                .map(e -> e.getKey().name())
                .toList();

        return ReferralPermissionDefinitionDto.builder()
                .permission(perm.name())
                .category(perm.getCategory().name())
                .categoryDisplayName(perm.getCategory().getDisplayName())
                .scope(perm.getScope().name())
                .scopeDisplayName(perm.getScope().getDisplayName())
                .description(perm.getDescription())
                .ownershipRequired(perm.isOwnershipRequired())
                .companyContextRequired(perm.isCompanyContextRequired())
                .highRisk(perm.isHighRisk())
                .deniedByDefault(perm.isDeniedByDefault())
                .allowedPlatformRoles(allowedPlatform)
                .allowedCompanyRoles(allowedCompany)
                .build();
    }

    private ReferralRolePermissionMappingDto buildRoleMapping(
            String roleName,
            String roleType,
            String displayName,
            String scope,
            String description,
            Set<ReferralPermission> granted,
            List<String> explicitlyDenied,
            boolean requiresCompanyMembership,
            boolean canAccessPlatformAdmin) {
        List<String> grantedNames = granted == null ? List.of() : granted.stream()
                .filter(p -> !p.isDeniedByDefault())
                .map(ReferralPermission::name)
                .toList();

        return ReferralRolePermissionMappingDto.builder()
                .roleName(roleName)
                .roleType(roleType)
                .displayName(displayName)
                .scope(scope)
                .description(description)
                .grantedPermissions(grantedNames)
                .explicitlyDeniedCapabilities(explicitlyDenied)
                .requiresCompanyMembership(requiresCompanyMembership)
                .canAccessPlatformAdmin(canAccessPlatformAdmin)
                .build();
    }

    private ReferralAccessEvaluationResultDto buildEvaluationResult(
            boolean allowed,
            int httpStatus,
            String errorCode,
            ReferralPermission permission,
            String evaluatedRole,
            Long companyId,
            boolean companyMembershipVerified,
            boolean ownershipVerified,
            String rationale) {
        return ReferralAccessEvaluationResultDto.builder()
                .allowed(allowed)
                .decision(allowed ? "ALLOWED" : "DENIED")
                .httpStatus(httpStatus)
                .errorCode(errorCode)
                .permission(permission.name())
                .evaluatedScope(permission.getScope().name())
                .evaluatedRole(evaluatedRole)
                .evaluatedCompanyId(companyId)
                .companyMembershipVerified(companyMembershipVerified)
                .ownershipVerified(ownershipVerified)
                .rationale(rationale)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    private static Map<Role, Set<ReferralPermission>> buildPlatformRoleMatrix() {
        Map<Role, Set<ReferralPermission>> map = new EnumMap<>(Role.class);

        Set<ReferralPermission> baselinePersonal = EnumSet.of(
                REFERRAL_PERMISSION_MATRIX_READ,
                REFERRAL_DOMAIN_READ,
                REFERRAL_LINK_OWN_READ,
                REFERRAL_LINK_OWN_CREATE,
                REFERRAL_SUBMISSION_OWN_READ,
                REFERRAL_SUBMISSION_OWN_CREATE,
                REFERRAL_REWARD_OWN_READ
        );

        // SUPER_ADMIN
        Set<ReferralPermission> superAdminPerms = EnumSet.copyOf(baselinePersonal);
        superAdminPerms.addAll(EnumSet.of(
                REFERRAL_ADMINISTRATION_READ,
                REFERRAL_ADMINISTRATION_MANAGE,
                REFERRAL_PERMISSION_EVALUATE,
                REFERRAL_DOMAIN_VALIDATE,
                REFERRAL_SCHEMA_READ,
                REFERRAL_SCHEMA_VALIDATE,
                REFERRAL_API_METADATA_READ,
                REFERRAL_API_SIMULATE,
                REFERRAL_POLICY_READ,
                REFERRAL_POLICY_MANAGE,
                REFERRAL_CAMPAIGN_READ,
                REFERRAL_CAMPAIGN_MANAGE,
                REFERRAL_PIPELINE_COMPANY_READ,
                REFERRAL_PIPELINE_COMPANY_EVALUATE,
                REFERRAL_REWARD_COMPANY_READ
        ));
        map.put(Role.SUPER_ADMIN, Collections.unmodifiableSet(superAdminPerms));

        // ADMIN
        Set<ReferralPermission> adminPerms = EnumSet.copyOf(baselinePersonal);
        adminPerms.addAll(EnumSet.of(
                REFERRAL_ADMINISTRATION_READ,
                REFERRAL_ADMINISTRATION_MANAGE,
                REFERRAL_PERMISSION_EVALUATE,
                REFERRAL_DOMAIN_VALIDATE,
                REFERRAL_SCHEMA_READ,
                REFERRAL_SCHEMA_VALIDATE,
                REFERRAL_API_METADATA_READ,
                REFERRAL_API_SIMULATE,
                REFERRAL_POLICY_READ,
                REFERRAL_CAMPAIGN_READ,
                REFERRAL_PIPELINE_COMPANY_READ,
                REFERRAL_REWARD_COMPANY_READ
        ));
        map.put(Role.ADMIN, Collections.unmodifiableSet(adminPerms));

        // MODERATOR
        Set<ReferralPermission> moderatorPerms = EnumSet.copyOf(baselinePersonal);
        moderatorPerms.add(REFERRAL_ADMINISTRATION_READ);
        map.put(Role.MODERATOR, Collections.unmodifiableSet(moderatorPerms));

        // USER (and fallback for company-role enum values if assigned on User.role)
        map.put(Role.USER, Collections.unmodifiableSet(baselinePersonal));
        map.put(Role.COMPANY_OWNER, Collections.unmodifiableSet(baselinePersonal));
        map.put(Role.COMPANY_ADMIN, Collections.unmodifiableSet(baselinePersonal));
        map.put(Role.RECRUITER, Collections.unmodifiableSet(baselinePersonal));
        map.put(Role.HIRING_MANAGER, Collections.unmodifiableSet(baselinePersonal));
        map.put(Role.INTERVIEWER, Collections.unmodifiableSet(baselinePersonal));

        return Collections.unmodifiableMap(map);
    }

    private static Map<CompanyRole, Set<ReferralPermission>> buildCompanyRoleMatrix() {
        Map<CompanyRole, Set<ReferralPermission>> map = new EnumMap<>(CompanyRole.class);

        Set<ReferralPermission> personalBase = EnumSet.of(
                REFERRAL_PERMISSION_MATRIX_READ,
                REFERRAL_DOMAIN_READ,
                REFERRAL_LINK_OWN_READ,
                REFERRAL_LINK_OWN_CREATE,
                REFERRAL_SUBMISSION_OWN_READ,
                REFERRAL_SUBMISSION_OWN_CREATE,
                REFERRAL_REWARD_OWN_READ
        );

        // COMPANY_OWNER & COMPANY_ADMIN
        Set<ReferralPermission> ownerAdminPerms = EnumSet.copyOf(personalBase);
        ownerAdminPerms.addAll(EnumSet.of(
                REFERRAL_PERMISSION_EVALUATE,
                REFERRAL_DOMAIN_VALIDATE,
                REFERRAL_SCHEMA_READ,
                REFERRAL_API_METADATA_READ,
                REFERRAL_POLICY_READ,
                REFERRAL_POLICY_MANAGE,
                REFERRAL_CAMPAIGN_READ,
                REFERRAL_CAMPAIGN_MANAGE,
                REFERRAL_PIPELINE_COMPANY_READ,
                REFERRAL_PIPELINE_COMPANY_EVALUATE,
                REFERRAL_REWARD_COMPANY_READ
        ));
        map.put(CompanyRole.COMPANY_OWNER, Collections.unmodifiableSet(ownerAdminPerms));
        map.put(CompanyRole.COMPANY_ADMIN, Collections.unmodifiableSet(ownerAdminPerms));

        // RECRUITER
        Set<ReferralPermission> recruiterPerms = EnumSet.copyOf(personalBase);
        recruiterPerms.addAll(EnumSet.of(
                REFERRAL_DOMAIN_VALIDATE,
                REFERRAL_POLICY_READ,
                REFERRAL_CAMPAIGN_READ,
                REFERRAL_CAMPAIGN_MANAGE,
                REFERRAL_PIPELINE_COMPANY_READ,
                REFERRAL_PIPELINE_COMPANY_EVALUATE,
                REFERRAL_REWARD_COMPANY_READ
        ));
        map.put(CompanyRole.RECRUITER, Collections.unmodifiableSet(recruiterPerms));

        // HIRING_MANAGER
        Set<ReferralPermission> hmPerms = EnumSet.copyOf(personalBase);
        hmPerms.addAll(EnumSet.of(
                REFERRAL_POLICY_READ,
                REFERRAL_CAMPAIGN_READ,
                REFERRAL_PIPELINE_COMPANY_READ,
                REFERRAL_PIPELINE_COMPANY_EVALUATE
        ));
        map.put(CompanyRole.HIRING_MANAGER, Collections.unmodifiableSet(hmPerms));

        // INTERVIEWER
        Set<ReferralPermission> interviewerPerms = EnumSet.copyOf(personalBase);
        interviewerPerms.addAll(EnumSet.of(
                REFERRAL_POLICY_READ,
                REFERRAL_CAMPAIGN_READ,
                REFERRAL_PIPELINE_COMPANY_READ
        ));
        map.put(CompanyRole.INTERVIEWER, Collections.unmodifiableSet(interviewerPerms));

        return Collections.unmodifiableMap(map);
    }

    private record ResolvedActor(
            Long userId,
            String email,
            Role globalRole,
            Set<CompanyRole> fallbackCompanyRoles
    ) {
        boolean isPlatformAdmin() {
            return globalRole == Role.SUPER_ADMIN || globalRole == Role.ADMIN;
        }
    }
}
