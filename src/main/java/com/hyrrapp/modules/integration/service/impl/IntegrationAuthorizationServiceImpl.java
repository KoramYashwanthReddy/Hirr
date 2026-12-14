package com.hyrrapp.modules.integration.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyRolePermission;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyRolePermissionRepository;
import com.hyrrapp.modules.integration.dto.RoleCapabilityMatrixItemDto;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.model.IntegrationActivityType;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.permission.dto.RoleIntegrationPermissionsDto;
import com.hyrrapp.modules.integration.permission.dto.UpdateRoleIntegrationPermissionsRequest;
import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service("integrationAuthorizationService")
@RequiredArgsConstructor
public class IntegrationAuthorizationServiceImpl implements IntegrationAuthorizationService {

    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRolePermissionRepository rolePermissionRepository;
    private final CompanyRepository companyRepository;
    private final IntegrationActivityLogRepository activityLogRepository;

    @Override
    @Transactional(readOnly = true)
    public boolean hasCapability(UserPrincipal principal, IntegrationCapability capability, IntegrationScope scope, Long targetCompanyId) {
        if (principal == null) {
            return false;
        }

        boolean isSuperAdmin = isPlatformAdmin(principal);

        // Platform Admin has all capabilities across all scopes
        if (isSuperAdmin) {
            return true;
        }

        // PLATFORM and SYSTEM scopes are restricted strictly to Platform Admins
        if (scope == IntegrationScope.PLATFORM || scope == IntegrationScope.SYSTEM) {
            return false;
        }

        // COMPANY SCOPE: Requires verified active membership in that specific company
        if (scope == IntegrationScope.COMPANY) {
            if (targetCompanyId == null) {
                targetCompanyId = resolvePrimaryCompanyId(principal);
            }
            if (targetCompanyId == null) {
                return false;
            }

            Optional<CompanyMember> memberOpt = companyMemberRepository.findByUserIdAndCompanyId(principal.getId(), targetCompanyId);
            if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
                log.warn("Access denied: User {} has no active membership in company {}", principal.getUsername(), targetCompanyId);
                return false;
            }

            CompanyRole companyRole = memberOpt.get().getRole();
            return evaluateCompanyRoleCapability(targetCompanyId, companyRole, capability);
        }

        // PERSONAL_USER SCOPE: Individual users manage their own connections
        if (scope == IntegrationScope.PERSONAL_USER) {
            return evaluatePersonalUserCapability(principal, capability);
        }

        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPermission(UserPrincipal principal, IntegrationPermission permission, IntegrationScope scope, Long targetCompanyId) {
        if (principal == null || permission == null) {
            return false;
        }
        if (permission.isPlatformRestricted() && !isPlatformAdmin(principal)) {
            return false;
        }
        return hasCapability(principal, permission.getUnderlyingCapability(), scope, targetCompanyId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canAccessScope(UserPrincipal principal, IntegrationScope scope, Long targetCompanyId) {
        if (principal == null) {
            return false;
        }
        if (isPlatformAdmin(principal)) {
            return true;
        }
        if (scope == IntegrationScope.PLATFORM || scope == IntegrationScope.SYSTEM) {
            return false;
        }
        if (scope == IntegrationScope.COMPANY) {
            if (targetCompanyId == null) {
                targetCompanyId = resolvePrimaryCompanyId(principal);
            }
            if (targetCompanyId == null) {
                return false;
            }
            return companyMemberRepository.findByUserIdAndCompanyId(principal.getId(), targetCompanyId)
                    .map(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElse(false);
        }
        return scope == IntegrationScope.PERSONAL_USER;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canTriggerAudit(UserPrincipal principal) {
        if (principal == null) {
            return false;
        }
        if (isPlatformAdmin(principal)) {
            return true;
        }
        if (principal.getAuthorities() != null) {
            for (GrantedAuthority ga : principal.getAuthorities()) {
                String auth = ga.getAuthority();
                if ("ROLE_COMPANY_OWNER".equals(auth) || "ROLE_COMPANY_ADMIN".equals(auth)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public Long resolvePrimaryCompanyId(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            return null;
        }
        List<CompanyMember> members = companyMemberRepository.findByUserId(principal.getId());
        return members.stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .map(m -> m.getCompany().getId())
                .findFirst()
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleCapabilityMatrixItemDto> getFullCapabilityMatrix() {
        List<RoleCapabilityMatrixItemDto> matrix = new ArrayList<>();

        // SUPER_ADMIN / ADMIN
        for (IntegrationCapability cap : IntegrationCapability.values()) {
            matrix.add(RoleCapabilityMatrixItemDto.builder()
                    .role("SUPER_ADMIN")
                    .capability(cap)
                    .scope(IntegrationScope.PLATFORM)
                    .permitted(true)
                    .readOnly(isReadOnlyCapability(cap))
                    .requiresCompanyMembership(false)
                    .requiresAuditLogging(!isReadOnlyCapability(cap))
                    .inScopeModule(cap == IntegrationCapability.VIEW_CATALOG || cap == IntegrationCapability.VIEW_DETAILS ? 1 : 2)
                    .rationale("Full system authority across platform operations")
                    .build());
        }

        // COMPANY_OWNER
        addCompanyRoleCapabilities(matrix, "COMPANY_OWNER", CompanyRole.COMPANY_OWNER);
        // COMPANY_ADMIN
        addCompanyRoleCapabilities(matrix, "COMPANY_ADMIN", CompanyRole.COMPANY_ADMIN);
        // RECRUITER
        addCompanyRoleCapabilities(matrix, "RECRUITER", CompanyRole.RECRUITER);
        // HIRING_MANAGER
        addCompanyRoleCapabilities(matrix, "HIRING_MANAGER", CompanyRole.HIRING_MANAGER);
        // INTERVIEWER
        addCompanyRoleCapabilities(matrix, "INTERVIEWER", CompanyRole.INTERVIEWER);
        // USER
        addUserCapabilities(matrix);

        return matrix;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleCapabilityMatrixItemDto> getCapabilitiesForUser(UserPrincipal principal) {
        List<RoleCapabilityMatrixItemDto> all = getFullCapabilityMatrix();
        if (principal == null) {
            return List.of();
        }
        if (isPlatformAdmin(principal)) {
            return all.stream().filter(m -> "SUPER_ADMIN".equals(m.getRole())).toList();
        }

        List<String> userRoles = new ArrayList<>();
        if (principal.getRole() != null) {
            userRoles.add(principal.getRole().name());
        }
        if (principal.getAuthorities() != null) {
            for (GrantedAuthority ga : principal.getAuthorities()) {
                String roleName = ga.getAuthority().replace("ROLE_", "");
                if (!userRoles.contains(roleName)) {
                    userRoles.add(roleName);
                }
            }
        }

        return all.stream()
                .filter(m -> userRoles.contains(m.getRole()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleIntegrationPermissionsDto> getCompanyRolePermissions(UserPrincipal principal, Long companyId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to view role permissions");
        }

        if (companyId == null) {
            companyId = resolvePrimaryCompanyId(principal);
        }

        boolean isPlatformAdmin = isPlatformAdmin(principal);
        if (!isPlatformAdmin) {
            if (companyId == null || !canAccessScope(principal, IntegrationScope.COMPANY, companyId)) {
                throw new AccessDeniedException("Access denied: You are not authorized to view permissions for company " + companyId);
            }
        }

        List<CompanyMember> activeMembers = companyId != null
                ? companyMemberRepository.findByCompanyId(companyId).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList()
                : List.of();

        List<RoleIntegrationPermissionsDto> dtos = new ArrayList<>();

        // 1. Platform Super Admin (System Role)
        dtos.add(RoleIntegrationPermissionsDto.builder()
                .role("SUPER_ADMIN")
                .roleDisplayName("Platform Super Administrator")
                .companyRole(false)
                .platformRole(true)
                .configurable(false)
                .permissions(Set.of(IntegrationPermission.values()))
                .memberNames(List.of("Platform Service & Admin Pool"))
                .memberCount(1)
                .build());

        // 2. Company Roles
        List<CompanyRole> companyRoles = List.of(
                CompanyRole.COMPANY_OWNER,
                CompanyRole.COMPANY_ADMIN,
                CompanyRole.RECRUITER,
                CompanyRole.HIRING_MANAGER,
                CompanyRole.INTERVIEWER
        );

        for (CompanyRole role : companyRoles) {
            Set<IntegrationPermission> effectivePerms = getEffectivePermissionsForRole(companyId, role);

            List<CompanyMember> roleMembers = activeMembers.stream()
                    .filter(m -> m.getRole() == role)
                    .toList();

            List<String> memberNames = roleMembers.stream()
                    .map(m -> m.getUser() != null && m.getUser().getName() != null ? m.getUser().getName() : "Team Member")
                    .toList();

            boolean configurable = (role != CompanyRole.COMPANY_OWNER); // Company Owner has unchangeable full authority

            dtos.add(RoleIntegrationPermissionsDto.builder()
                    .role(role.name())
                    .roleDisplayName(role.getDisplayName())
                    .companyRole(true)
                    .platformRole(false)
                    .configurable(configurable)
                    .permissions(effectivePerms)
                    .memberNames(memberNames)
                    .memberCount(memberNames.size())
                    .build());
        }

        // 3. Candidate / Personal User
        dtos.add(RoleIntegrationPermissionsDto.builder()
                .role("USER")
                .roleDisplayName("Individual Account / Candidate")
                .companyRole(false)
                .platformRole(false)
                .configurable(false)
                .permissions(getDefaultPermissionsForPersonalUser())
                .memberNames(List.of("Individual accounts"))
                .memberCount(0)
                .build());

        return dtos;
    }

    @Override
    @Transactional
    public RoleIntegrationPermissionsDto updateCompanyRolePermissions(
            UserPrincipal principal,
            Long companyId,
            UpdateRoleIntegrationPermissionsRequest request) {

        if (principal == null) {
            throw new AccessDeniedException("Authentication required to update role permissions");
        }

        final Long effectiveCompanyId = (companyId != null) ? companyId : resolvePrimaryCompanyId(principal);
        if (effectiveCompanyId == null) {
            throw new BadRequestException("Target companyId is required");
        }

        // Caller must be Platform Admin or Company Owner / Admin of this company
        boolean isPlatformAdmin = isPlatformAdmin(principal);
        if (!isPlatformAdmin) {
            Optional<CompanyMember> memberOpt = companyMemberRepository.findByUserIdAndCompanyId(principal.getId(), effectiveCompanyId);
            if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
                throw new AccessDeniedException("Access denied: You are not an active member of company " + effectiveCompanyId);
            }
            CompanyRole callerRole = memberOpt.get().getRole();
            if (callerRole != CompanyRole.COMPANY_OWNER && callerRole != CompanyRole.COMPANY_ADMIN) {
                throw new AccessDeniedException("Only Company Owners and Company Admins can configure role integration permissions");
            }
            // Company Admin cannot alter Company Owner permissions
            if (request.getRole() == CompanyRole.COMPANY_OWNER) {
                throw new AccessDeniedException("Company Owner permissions are immutable root policies");
            }
        }

        CompanyRole targetRole = request.getRole();
        if (targetRole == CompanyRole.COMPANY_OWNER) {
            throw new BadRequestException("Company Owner permissions cannot be modified; owners always possess full authority");
        }

        // Prevent privilege escalation: Company roles can never receive platform-restricted permissions or catalog management
        Set<IntegrationPermission> sanitizedPermissions = new HashSet<>();
        for (IntegrationPermission perm : request.getPermissions()) {
            if (perm.isPlatformRestricted() || perm == IntegrationPermission.INTEGRATION_CATALOG_MANAGE) {
                log.warn("Stripped unauthorized platform-restricted permission {} from role update for company {}", perm, effectiveCompanyId);
                continue;
            }
            sanitizedPermissions.add(perm);
        }

        Company company = companyRepository.findById(effectiveCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + effectiveCompanyId));

        CompanyRolePermission entity = rolePermissionRepository.findByCompanyIdAndRole(effectiveCompanyId, targetRole)
                .orElseGet(() -> CompanyRolePermission.builder()
                        .company(company)
                        .role(targetRole)
                        .build());

        // Extract permission keys
        List<String> existingPermKeys = new ArrayList<>();
        if (entity.getPermissions() != null && !entity.getPermissions().isBlank()) {
            existingPermKeys.addAll(Arrays.stream(entity.getPermissions().split(","))
                    .map(String::trim)
                    .filter(s -> !s.startsWith("INTEG_") && !s.startsWith("INTEGRATION_"))
                    .toList());
        }

        // Add integration permissions prefixed with INTEG_
        List<String> newIntegKeys = sanitizedPermissions.stream()
                .map(IntegrationPermission::name)
                .collect(Collectors.toList());

        List<String> combined = new ArrayList<>(existingPermKeys);
        combined.addAll(newIntegKeys);
        entity.setPermissions(String.join(",", combined));
        entity.setActive(true);

        rolePermissionRepository.save(entity);

        // Record Audit Event
        recordAuditLog(
                effectiveCompanyId,
                principal,
                "Configured integration permissions for role " + targetRole.getDisplayName() + ": " + sanitizedPermissions.size() + " permissions granted. Reason: " + request.getReason()
        );

        log.info("Updated integration permissions for companyId={} role={} by user={}",
                effectiveCompanyId, targetRole, principal.getUsername());

        // Return updated DTO
        List<CompanyMember> roleMembers = companyMemberRepository.findByCompanyId(effectiveCompanyId).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE && m.getRole() == targetRole)
                .toList();

        List<String> memberNames = roleMembers.stream()
                .map(m -> m.getUser() != null && m.getUser().getName() != null ? m.getUser().getName() : "Team Member")
                .toList();

        return RoleIntegrationPermissionsDto.builder()
                .role(targetRole.name())
                .roleDisplayName(targetRole.getDisplayName())
                .companyRole(true)
                .platformRole(false)
                .configurable(true)
                .permissions(sanitizedPermissions)
                .memberNames(memberNames)
                .memberCount(memberNames.size())
                .build();
    }

    private Set<IntegrationPermission> getEffectivePermissionsForRole(Long companyId, CompanyRole role) {
        if (role == CompanyRole.COMPANY_OWNER) {
            // Full non-platform integration permissions
            return Arrays.stream(IntegrationPermission.values())
                    .filter(p -> !p.isPlatformRestricted() && p != IntegrationPermission.INTEGRATION_CATALOG_MANAGE)
                    .collect(Collectors.toSet());
        }

        if (companyId != null) {
            Optional<CompanyRolePermission> customOpt = rolePermissionRepository.findByCompanyIdAndRole(companyId, role);
            if (customOpt.isPresent() && customOpt.get().getPermissions() != null) {
                String[] tokens = customOpt.get().getPermissions().split(",");
                Set<IntegrationPermission> parsed = new HashSet<>();
                for (String t : tokens) {
                    try {
                        IntegrationPermission perm = IntegrationPermission.fromString(t.trim());
                        if (perm != null && !perm.isPlatformRestricted()) {
                            parsed.add(perm);
                        }
                    } catch (Exception ignored) {
                        // Ignore non-integration company permissions stored in same column
                    }
                }
                if (!parsed.isEmpty()) {
                    return parsed;
                }
            }
        }

        return getDefaultPermissionsForCompanyRole(role);
    }

    private Set<IntegrationPermission> getDefaultPermissionsForCompanyRole(CompanyRole role) {
        return switch (role) {
            case COMPANY_OWNER -> Arrays.stream(IntegrationPermission.values())
                    .filter(p -> !p.isPlatformRestricted() && p != IntegrationPermission.INTEGRATION_CATALOG_MANAGE)
                    .collect(Collectors.toSet());

            case COMPANY_ADMIN -> Set.of(
                    IntegrationPermission.INTEGRATION_CATALOG_READ,
                    IntegrationPermission.INTEGRATION_INSTANCE_READ,
                    IntegrationPermission.INTEGRATION_INSTANCE_CREATE,
                    IntegrationPermission.INTEGRATION_INSTANCE_UPDATE,
                    IntegrationPermission.INTEGRATION_INSTANCE_DELETE,
                    IntegrationPermission.INTEGRATION_AUTH_INITIATE,
                    IntegrationPermission.INTEGRATION_CONNECT,
                    IntegrationPermission.INTEGRATION_DISCONNECT,
                    IntegrationPermission.INTEGRATION_TEST,
                    IntegrationPermission.INTEGRATION_TOGGLE_STATUS,
                    IntegrationPermission.INTEGRATION_CREDENTIAL_READ,
                    IntegrationPermission.INTEGRATION_CREDENTIAL_MANAGE,
                    IntegrationPermission.INTEGRATION_API_KEY_READ,
                    IntegrationPermission.INTEGRATION_API_KEY_MANAGE,
                    IntegrationPermission.INTEGRATION_OWNERSHIP_READ,
                    IntegrationPermission.INTEGRATION_OWNERSHIP_TRANSFER,
                    IntegrationPermission.INTEGRATION_POLICY_MANAGE,
                    IntegrationPermission.INTEGRATION_COMPANY_SETTINGS_MANAGE,
                    IntegrationPermission.INTEGRATION_WEBHOOK_READ,
                    IntegrationPermission.INTEGRATION_WEBHOOK_MANAGE,
                    IntegrationPermission.INTEGRATION_LOG_READ,
                    IntegrationPermission.INTEGRATION_METRICS_READ,
                    IntegrationPermission.INTEGRATION_AUDIT_READ,
                    IntegrationPermission.INTEGRATION_PERMISSION_READ,
                    IntegrationPermission.INTEGRATION_PERMISSION_MANAGE
            );

            case RECRUITER -> Set.of(
                    IntegrationPermission.INTEGRATION_CATALOG_READ,
                    IntegrationPermission.INTEGRATION_INSTANCE_READ,
                    IntegrationPermission.INTEGRATION_AUTH_INITIATE,
                    IntegrationPermission.INTEGRATION_CONNECT,
                    IntegrationPermission.INTEGRATION_TEST,
                    IntegrationPermission.INTEGRATION_OWNERSHIP_READ
            );

            case HIRING_MANAGER -> Set.of(
                    IntegrationPermission.INTEGRATION_CATALOG_READ,
                    IntegrationPermission.INTEGRATION_INSTANCE_READ,
                    IntegrationPermission.INTEGRATION_TEST,
                    IntegrationPermission.INTEGRATION_OWNERSHIP_READ
            );

            case INTERVIEWER -> Set.of(
                    IntegrationPermission.INTEGRATION_CATALOG_READ,
                    IntegrationPermission.INTEGRATION_INSTANCE_READ,
                    IntegrationPermission.INTEGRATION_OWNERSHIP_READ
            );
        };
    }

    private Set<IntegrationPermission> getDefaultPermissionsForPersonalUser() {
        return Set.of(
                IntegrationPermission.INTEGRATION_CATALOG_READ,
                IntegrationPermission.INTEGRATION_INSTANCE_READ,
                IntegrationPermission.INTEGRATION_INSTANCE_CREATE,
                IntegrationPermission.INTEGRATION_INSTANCE_UPDATE,
                IntegrationPermission.INTEGRATION_CONNECT,
                IntegrationPermission.INTEGRATION_DISCONNECT,
                IntegrationPermission.INTEGRATION_TEST,
                IntegrationPermission.INTEGRATION_TOGGLE_STATUS,
                IntegrationPermission.INTEGRATION_CREDENTIAL_READ,
                IntegrationPermission.INTEGRATION_CREDENTIAL_MANAGE,
                IntegrationPermission.INTEGRATION_API_KEY_READ,
                IntegrationPermission.INTEGRATION_API_KEY_MANAGE,
                IntegrationPermission.INTEGRATION_OWNERSHIP_READ,
                IntegrationPermission.INTEGRATION_OWNERSHIP_TRANSFER
        );
    }

    private static final Set<Role> PLATFORM_ADMIN_ROLES = Set.of(
            Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.ADMIN,
            Role.SECURITY_ADMIN, Role.AUDIT_ADMIN, Role.COMPLIANCE_ADMIN, Role.SUPPORT_ADMIN
    );

    private static final Set<String> PLATFORM_ADMIN_AUTHORITIES = Set.of(
            "ROLE_SUPER_ADMIN", "ROLE_SYSTEM_ADMIN", "ROLE_ADMIN",
            "ROLE_SECURITY_ADMIN", "ROLE_AUDIT_ADMIN", "ROLE_COMPLIANCE_ADMIN", "ROLE_SUPPORT_ADMIN"
    );

    private boolean isPlatformAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() != null && PLATFORM_ADMIN_ROLES.contains(principal.getRole())) {
            return true;
        }
        if (principal.getAuthorities() != null) {
            for (GrantedAuthority ga : principal.getAuthorities()) {
                if (PLATFORM_ADMIN_AUTHORITIES.contains(ga.getAuthority())) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean evaluateCompanyRoleCapability(Long companyId, CompanyRole role, IntegrationCapability capability) {
        if (role == null) {
            return false;
        }
        // Global catalog management is strictly a platform-level administrative capability
        if (capability == IntegrationCapability.MANAGE_CATALOG) {
            return false;
        }

        // Check if custom override exists for this company role
        Set<IntegrationPermission> effectivePerms = getEffectivePermissionsForRole(companyId, role);
        return effectivePerms.stream().anyMatch(p -> p.getUnderlyingCapability() == capability);
    }

    private boolean evaluatePersonalUserCapability(UserPrincipal principal, IntegrationCapability capability) {
        return capability == IntegrationCapability.VIEW_CATALOG
                || capability == IntegrationCapability.VIEW_DETAILS
                || capability == IntegrationCapability.VIEW_OWNERSHIP_METADATA
                || capability == IntegrationCapability.TRANSFER_OWNERSHIP
                || capability == IntegrationCapability.ADD_INTEGRATION
                || capability == IntegrationCapability.CONFIGURE_INTEGRATION
                || capability == IntegrationCapability.INITIATE_AUTH
                || capability == IntegrationCapability.CONNECT_ACCOUNT
                || capability == IntegrationCapability.TEST_CONNECTION
                || capability == IntegrationCapability.TOGGLE_STATUS
                || capability == IntegrationCapability.DISCONNECT
                || capability == IntegrationCapability.MANAGE_CREDENTIALS;
    }

    private void addCompanyRoleCapabilities(List<RoleCapabilityMatrixItemDto> matrix, String roleName, CompanyRole role) {
        for (IntegrationCapability cap : IntegrationCapability.values()) {
            boolean permitted = evaluateCompanyRoleCapability(null, role, cap);
            matrix.add(RoleCapabilityMatrixItemDto.builder()
                    .role(roleName)
                    .capability(cap)
                    .scope(IntegrationScope.COMPANY)
                    .permitted(permitted)
                    .readOnly(isReadOnlyCapability(cap))
                    .requiresCompanyMembership(true)
                    .requiresAuditLogging(!isReadOnlyCapability(cap))
                    .inScopeModule(cap == IntegrationCapability.VIEW_CATALOG || cap == IntegrationCapability.VIEW_DETAILS ? 1 : 3)
                    .rationale("Company scope authority granted based on company role: " + role.getDisplayName())
                    .build());
        }
    }

    private void addUserCapabilities(List<RoleCapabilityMatrixItemDto> matrix) {
        for (IntegrationCapability cap : IntegrationCapability.values()) {
            boolean permitted = (cap == IntegrationCapability.VIEW_CATALOG
                    || cap == IntegrationCapability.VIEW_DETAILS
                    || cap == IntegrationCapability.INITIATE_AUTH
                    || cap == IntegrationCapability.CONNECT_ACCOUNT
                    || cap == IntegrationCapability.TEST_CONNECTION
                    || cap == IntegrationCapability.TOGGLE_STATUS
                    || cap == IntegrationCapability.DISCONNECT);

            matrix.add(RoleCapabilityMatrixItemDto.builder()
                    .role("USER")
                    .capability(cap)
                    .scope(IntegrationScope.PERSONAL_USER)
                    .permitted(permitted)
                    .readOnly(isReadOnlyCapability(cap))
                    .requiresCompanyMembership(false)
                    .requiresAuditLogging(!isReadOnlyCapability(cap))
                    .inScopeModule(cap == IntegrationCapability.VIEW_CATALOG || cap == IntegrationCapability.VIEW_DETAILS ? 1 : 2)
                    .rationale("Personal integration scope authority for candidate/user calendar and notification syncing")
                    .build());
        }
    }

    private boolean isReadOnlyCapability(IntegrationCapability cap) {
        return cap == IntegrationCapability.VIEW_CATALOG
                || cap == IntegrationCapability.VIEW_DETAILS
                || cap == IntegrationCapability.VIEW_LOGS
                || cap == IntegrationCapability.VIEW_METRICS
                || cap == IntegrationCapability.VIEW_AUDIT_EVENTS;
    }

    private void recordAuditLog(Long companyId, UserPrincipal principal, String details) {
        try {
            IntegrationActivityLog logEntry = IntegrationActivityLog.builder()
                    .instanceId(0L)
                    .providerId("PLATFORM")
                    .eventType(IntegrationActivityType.STATUS_CHANGED)
                    .previousStatus(IntegrationLifecycleState.CONNECTED)
                    .newStatus(IntegrationLifecycleState.CONNECTED)
                    .performedBy(principal.getUsername())
                    .userRole(principal.getRole() != null ? principal.getRole().name() : "USER")
                    .scope(IntegrationScope.COMPANY)
                    .details(details)
                    .build();
            activityLogRepository.save(logEntry);
        } catch (Exception ex) {
            log.error("Failed to persist permission activity log: {}", ex.getMessage());
        }
    }
}
