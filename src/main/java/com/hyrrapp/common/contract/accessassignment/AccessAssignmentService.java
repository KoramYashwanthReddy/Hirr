package com.hyrrapp.common.contract.accessassignment;

import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.*;

@Service
@RequiredArgsConstructor
public class AccessAssignmentService {
    @Value("${hyrrapp.iam.temporal-access.max-duration:PT168H}")
    private Duration maximumTemporalDuration;
    private final RoleAssignmentRepository roleAssignments;
    private final PermissionGrantRepository permissionGrants;
    private final AccessAssignmentAuditRepository audit;
    private final UserRepository users;
    private final CompanyMemberRepository companyMembers;
    private final RoleRegistryService roleRegistry;
    private final PermissionRegistryService permissionRegistry;
    private final GrantAuthorityService grantAuthority;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final TenantAuthorizationService tenantAuthorization;

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public AssignmentResponse createRole(CreateRoleAssignmentRequest request, UserPrincipal actor) {
        authorizeMutation(request.scopeType(), request.tenantId(), actor);
        User target = activeTarget(request.principalId());
        validateTargetScopeEligibility(target, request.scopeType(), request.tenantId());
        rejectSelfAssignment(target, actor);
        requireGrantAuthority(new com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels.GrantRequest(
                com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels.Operation.ASSIGN_ROLE, target.getId(),
                request.scopeType(), request.tenantId(), request.canonicalRole(), null, "role-assignment"), "ROLE", actor);
        if (!roleRegistry.policy().productionActivationEnabled()) {
            throw new AccessDeniedException("Role assignment activation requires verified canonical role authority");
        }
        String role = canonicalRole(request.canonicalRole());
        validateScope(request.scopeType(), request.tenantId(), request.scopeId(), role);
        authorizeMutation(request.scopeType(), request.tenantId(), actor);
        if (request.source() != AssignmentSource.ADMINISTRATIVE) {
            throw new BadRequestException("Client-created role assignments must use the administrative source");
        }
        if (roleAssignments.existsByPrincipalIdAndCanonicalRoleAndScopeTypeAndTenantIdAndScopeIdAndSourceAndStatus(
                target.getId(), role, request.scopeType(), request.tenantId(), request.scopeId(), request.source(), AssignmentStatus.ACTIVE)) {
            throw new BadRequestException("An equivalent active role assignment already exists");
        }
        Instant now = Instant.now();
        TemporalWindow window = temporalWindow(request.effectiveFrom(), request.expiresAt(), now);
        RoleAssignmentEntity entity = RoleAssignmentEntity.builder().principalId(target.getId()).canonicalRole(role)
                .scopeType(request.scopeType()).tenantId(request.tenantId()).scopeId(normalize(request.scopeId()))
                .source(request.source()).status(window.scheduled() ? AssignmentStatus.PENDING : AssignmentStatus.ACTIVE).assignedBy(actor.getUsername())
                .justification(request.justification().trim()).effectiveAt(window.effectiveFrom()).expiresAt(window.expiresAt())
                .activatedAt(window.scheduled() ? null : now).build();
        RoleAssignmentEntity saved = roleAssignments.save(entity);
        record("ROLE", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "CREATE", actor, saved.getJustification());
        return toResponse(saved);
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public PermissionGrantResponse createPermission(CreatePermissionGrantRequest request, UserPrincipal actor) {
        authorizeMutation(request.scopeType(), request.tenantId(), actor);
        User target = activeTarget(request.principalId());
        validateTargetScopeEligibility(target, request.scopeType(), request.tenantId());
        rejectSelfAssignment(target, actor);
        requireGrantAuthority(new com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels.GrantRequest(
                com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels.Operation.ASSIGN_DIRECT_PERMISSION, target.getId(),
                request.scopeType(), request.tenantId(), null, request.canonicalPermission(), "direct-permission-grant"), "PERMISSION", actor);
        if (!permissionRegistry.policy().productionActivationEnabled()) {
            throw new AccessDeniedException("Permission assignment activation requires verified canonical permission authority");
        }
        PermissionRegistryModels.PermissionDefinition permission = canonicalPermission(request.canonicalPermission());
        validateScope(request.scopeType(), request.tenantId(), request.scopeId(), request.scopeType() == ScopeType.PLATFORM ? "CORE_SYSTEM:PERMISSION" : "COMPANY:PERMISSION");
        authorizeMutation(request.scopeType(), request.tenantId(), actor);
        if (request.source() != AssignmentSource.ADMINISTRATIVE) {
            throw new BadRequestException("Client-created permission grants must use the administrative source");
        }
        if (!permission.assignable() || !permission.grantable() || permission.status() != PermissionRegistryModels.Status.REGISTERED) {
            throw new BadRequestException("The canonical permission is not approved for direct assignment");
        }
        PermissionRegistryModels.ScopeType requiredScope = request.scopeType() == ScopeType.PLATFORM
                ? PermissionRegistryModels.ScopeType.PLATFORM : PermissionRegistryModels.ScopeType.COMPANY;
        if (!permission.scopes().contains(requiredScope)) throw new BadRequestException("Permission is not valid for the requested scope");
        String canonical = permission.canonicalId();
        if (permissionGrants.existsByPrincipalIdAndCanonicalPermissionAndEffectAndScopeTypeAndTenantIdAndScopeId(
                target.getId(), canonical, request.effect(), request.scopeType(), request.tenantId(), request.scopeId())) {
            throw new BadRequestException("An equivalent permission grant already exists");
        }
        Instant now = Instant.now();
        TemporalWindow window = temporalWindow(request.effectiveFrom(), request.expiresAt(), now);
        PermissionGrantEntity entity = PermissionGrantEntity.builder().principalId(target.getId()).canonicalPermission(canonical)
                .scopeType(request.scopeType()).tenantId(request.tenantId()).scopeId(normalize(request.scopeId()))
                .source(request.source()).effect(request.effect()).status(window.scheduled() ? AssignmentStatus.PENDING : AssignmentStatus.ACTIVE).grantedBy(actor.getUsername())
                .justification(request.justification().trim()).effectiveAt(window.effectiveFrom()).expiresAt(window.expiresAt())
                .activatedAt(window.scheduled() ? null : now).build();
        PermissionGrantEntity saved = permissionGrants.save(entity);
        record("PERMISSION", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "CREATE", actor, saved.getJustification());
        return toResponse(saved);
    }

    @Transactional
    public AssignmentResponse revokeRole(long id, RevokeRequest request, UserPrincipal actor) {
        RoleAssignmentEntity entity = roleAssignments.findById(id).orElseThrow(() -> new BadRequestException("Role assignment was not found"));
        authorizeMutation(entity.getScopeType(), entity.getTenantId(), actor);
        checkVersion(entity.getVersion(), request.expectedVersion());
        if (entity.getStatus() == AssignmentStatus.REVOKED) return toResponse(entity);
        entity.setStatus(AssignmentStatus.REVOKED);
        entity.setRevokedAt(Instant.now());
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        RoleAssignmentEntity saved = roleAssignments.save(entity);
        record("ROLE", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "REVOKE", actor, request.reason().trim());
        publishInvalidation("ROLE", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), saved.getSecurityRevision(), "REVOKED");
        return toResponse(saved);
    }

    @Transactional
    public PermissionGrantResponse revokePermission(long id, RevokeRequest request, UserPrincipal actor) {
        PermissionGrantEntity entity = permissionGrants.findById(id).orElseThrow(() -> new BadRequestException("Permission grant was not found"));
        authorizeMutation(entity.getScopeType(), entity.getTenantId(), actor);
        checkVersion(entity.getVersion(), request.expectedVersion());
        if (entity.getStatus() == AssignmentStatus.REVOKED) return toResponse(entity);
        entity.setStatus(AssignmentStatus.REVOKED);
        entity.setRevokedAt(Instant.now());
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        PermissionGrantEntity saved = permissionGrants.save(entity);
        record("PERMISSION", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "REVOKE", actor, request.reason().trim());
        publishInvalidation("PERMISSION", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), saved.getSecurityRevision(), "REVOKED");
        return toResponse(saved);
    }

    @Transactional
    public AssignmentResponse suspendRole(long id, SuspendRequest request, UserPrincipal actor) {
        RoleAssignmentEntity entity = roleAssignments.findById(id).orElseThrow(() -> new BadRequestException("Role assignment was not found"));
        authorizeMutation(entity.getScopeType(), entity.getTenantId(), actor);
        checkVersion(entity.getVersion(), request.expectedVersion());
        if (entity.getStatus() != AssignmentStatus.ACTIVE) throw new BadRequestException("Only active role assignments can be suspended");
        entity.setStatus(AssignmentStatus.SUSPENDED);
        entity.setSuspendedAt(Instant.now());
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        RoleAssignmentEntity saved = roleAssignments.save(entity);
        record("ROLE", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "SUSPEND", actor, request.reason().trim());
        publishInvalidation("ROLE", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), saved.getSecurityRevision(), "SUSPENDED");
        return toResponse(saved);
    }

    @Transactional
    public PermissionGrantResponse suspendPermission(long id, SuspendRequest request, UserPrincipal actor) {
        PermissionGrantEntity entity = permissionGrants.findById(id).orElseThrow(() -> new BadRequestException("Permission grant was not found"));
        authorizeMutation(entity.getScopeType(), entity.getTenantId(), actor);
        checkVersion(entity.getVersion(), request.expectedVersion());
        if (entity.getStatus() != AssignmentStatus.ACTIVE) throw new BadRequestException("Only active permission grants can be suspended");
        entity.setStatus(AssignmentStatus.SUSPENDED);
        entity.setSuspendedAt(Instant.now());
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        PermissionGrantEntity saved = permissionGrants.save(entity);
        record("PERMISSION", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "SUSPEND", actor, request.reason().trim());
        publishInvalidation("PERMISSION", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), saved.getSecurityRevision(), "SUSPENDED");
        return toResponse(saved);
    }

    @Transactional
    public int expireDueAssignments(Instant now) {
        int expired = 0;
        for (RoleAssignmentEntity entity : expiringRoles(now)) {
            entity.setStatus(AssignmentStatus.EXPIRED);
            entity.setExpiredAt(now);
            entity.setSecurityRevision(entity.getSecurityRevision() + 1);
            RoleAssignmentEntity saved = roleAssignments.save(entity);
            record("ROLE", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "EXPIRE", null, "Assignment validity elapsed");
            publishInvalidation("ROLE", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), saved.getSecurityRevision(), "EXPIRED");
            expired++;
        }
        for (PermissionGrantEntity entity : expiringPermissions(now)) {
            entity.setStatus(AssignmentStatus.EXPIRED);
            entity.setExpiredAt(now);
            entity.setSecurityRevision(entity.getSecurityRevision() + 1);
            PermissionGrantEntity saved = permissionGrants.save(entity);
            record("PERMISSION", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "EXPIRE", null, "Assignment validity elapsed");
            publishInvalidation("PERMISSION", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), saved.getSecurityRevision(), "EXPIRED");
            expired++;
        }
        return expired;
    }

    private List<RoleAssignmentEntity> expiringRoles(Instant now) {
        return java.util.stream.Stream.concat(
                roleAssignments.findExpiringForUpdate(AssignmentStatus.ACTIVE, now).stream(),
                roleAssignments.findExpiringForUpdate(AssignmentStatus.PENDING, now).stream()).toList();
    }

    private List<PermissionGrantEntity> expiringPermissions(Instant now) {
        return java.util.stream.Stream.concat(
                permissionGrants.findExpiringForUpdate(AssignmentStatus.ACTIVE, now).stream(),
                permissionGrants.findExpiringForUpdate(AssignmentStatus.PENDING, now).stream()).toList();
    }

    /** Scheduler convenience only: authorization still evaluates the persisted UTC interval on every decision. */
    @Transactional
    public int activateDueAssignments(Instant now) {
        int activated = 0;
        for (RoleAssignmentEntity entity : roleAssignments.findActivatingForUpdate(AssignmentStatus.PENDING, now)) {
            entity.setStatus(AssignmentStatus.ACTIVE); entity.setActivatedAt(now); entity.setSecurityRevision(entity.getSecurityRevision() + 1);
            RoleAssignmentEntity saved = roleAssignments.save(entity);
            record("ROLE", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "ACTIVATE", null, "Scheduled validity began");
            publishInvalidation("ROLE", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), saved.getSecurityRevision(), "ACTIVE"); activated++;
        }
        for (PermissionGrantEntity entity : permissionGrants.findActivatingForUpdate(AssignmentStatus.PENDING, now)) {
            entity.setStatus(AssignmentStatus.ACTIVE); entity.setActivatedAt(now); entity.setSecurityRevision(entity.getSecurityRevision() + 1);
            PermissionGrantEntity saved = permissionGrants.save(entity);
            record("PERMISSION", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "ACTIVATE", null, "Scheduled validity began");
            publishInvalidation("PERMISSION", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), saved.getSecurityRevision(), "ACTIVE"); activated++;
        }
        return activated;
    }

    @Transactional(readOnly = true)
    public PrincipalAccessResponse inspect(long principalId, Long tenantId, UserPrincipal actor) {
        authorizeRead(tenantId, actor);
        activeTarget(principalId);
        List<AssignmentResponse> roles = roleAssignments.findByPrincipalIdOrderByIdAsc(principalId).stream()
                .filter(item -> tenantId == null || tenantId.equals(item.getTenantId())).map(this::toResponse).toList();
        List<PermissionGrantResponse> permissions = permissionGrants.findByPrincipalIdOrderByIdAsc(principalId).stream()
                .filter(item -> tenantId == null || tenantId.equals(item.getTenantId())).map(this::toResponse).toList();
        return new PrincipalAccessResponse(principalId, roles, permissions);
    }

    private User activeTarget(Long principalId) {
        User target = users.findById(principalId).orElseThrow(() -> new BadRequestException("Target principal was not found"));
        if (!target.isEnabled() || target.isDeleted()) throw new BadRequestException("Target principal is not active");
        return target;
    }

    private void validateTargetScopeEligibility(User target, ScopeType scopeType, Long tenantId) {
        if (scopeType == ScopeType.COMPANY && companyMembers.findByCompanyIdAndUserId(tenantId, target.getId())
                .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
            throw new BadRequestException("Target principal requires active membership in the assignment tenant");
        }
    }

    private void requireGrantAuthority(com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels.GrantRequest request,
                                       String targetType, UserPrincipal actor) {
        try {
            grantAuthority.requireAuthorized(request, actor);
        } catch (AccessDeniedException ex) {
            record(targetType, 0L, request.targetPrincipalId(), request.tenantId(), "DENY_" + request.operation(), actor,
                    "Grant authority unavailable or denied");
            throw ex;
        }
    }

    private String canonicalRole(String raw) {
        String requested = raw.trim().toUpperCase(Locale.ROOT);
        return roleRegistry.definitions().stream().map(RoleRegistryDtos.RoleDefinition::canonicalId)
                .filter(requested::equals).findFirst()
                .orElseThrow(() -> new BadRequestException("Unknown canonical role identifier"));
    }

    private PermissionRegistryModels.PermissionDefinition canonicalPermission(String raw) {
        String requested = raw.trim().toLowerCase(Locale.ROOT);
        return permissionRegistry.definitions().stream()
                .filter(item -> item.canonicalId().equalsIgnoreCase(raw.trim()) || item.key().equals(requested))
                .findFirst().orElseThrow(() -> new BadRequestException("Unknown canonical permission identifier"));
    }

    private void validateScope(ScopeType scopeType, Long tenantId, String scopeId, String role) {
        if (scopeId != null && !scopeId.isBlank()) throw new BadRequestException("Only platform and company scopes are currently supported");
        if (scopeType == ScopeType.PLATFORM && (tenantId != null || !role.startsWith("CORE_SYSTEM:"))) {
            throw new BadRequestException("Platform assignments require a core system role and no tenant");
        }
        if (scopeType == ScopeType.COMPANY && (tenantId == null || !role.startsWith("COMPANY:"))) {
            throw new BadRequestException("Company assignments require a company role and tenant");
        }
    }

    private void authorizeMutation(ScopeType scopeType, Long tenantId, UserPrincipal actor) {
        requireEligibleActor(actor);
        if (scopeType == null) throw new BadRequestException("Assignment scope is required");
        if (scopeType == ScopeType.COMPANY) {
            tenantAuthorization.requireTenantRole(tenantId, actor,
                    com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                    com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
        } else if (!isGlobalAdmin(actor)) {
            throw new AccessDeniedException("Platform-scoped assignment administration is restricted");
        }
    }

    private void authorizeRead(Long tenantId, UserPrincipal actor) {
        requireEligibleActor(actor);
        if (tenantId == null) {
            if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Global assignment inspection is restricted");
        } else tenantAuthorization.requireTenantRole(tenantId, actor,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
    }

    private void rejectSelfAssignment(User target, UserPrincipal actor) {
        if (actor == null || actor.getId() == null || actor.getId().equals(target.getId())) {
            throw new AccessDeniedException("Self-assignment is not permitted");
        }
    }

    private boolean isGlobalAdmin(UserPrincipal actor) {
        return actor != null && actor.getRole() != null && Set.of(Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN).contains(actor.getRole());
    }

    private void checkVersion(long current, Long expected) {
        if (expected == null || expected < 0) throw new BadRequestException("Expected assignment version is required");
        if (current != expected) throw new BadRequestException("Assignment version is stale; reload before retrying");
    }

    private void requireEligibleActor(UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
    }

    private String normalize(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    private TemporalWindow temporalWindow(Instant requestedStart, Instant requestedEnd, Instant now) {
        Instant start = requestedStart == null ? now : requestedStart;
        if (start.isBefore(now)) throw new BadRequestException("Temporal access cannot begin in the past");
        if (requestedEnd == null) return new TemporalWindow(start, null, start.isAfter(now));
        if (!requestedEnd.isAfter(start) || !requestedEnd.isAfter(now)) throw new BadRequestException("Expiration must be after the effective start and current time");
        if (Duration.between(start, requestedEnd).compareTo(maximumTemporalDuration) > 0) {
            throw new BadRequestException("Requested access duration exceeds the configured maximum");
        }
        return new TemporalWindow(start, requestedEnd, start.isAfter(now));
    }

    private record TemporalWindow(Instant effectiveFrom, Instant expiresAt, boolean scheduled) { }

    private void record(String targetType, Long targetId, Long principalId, Long tenantId, String action, UserPrincipal actor, String details) {
        audit.save(AccessAssignmentAuditEntity.builder().targetType(targetType).targetId(targetId).principalId(principalId)
                .tenantId(tenantId).action(action).actor(actor == null ? "SYSTEM" : actor.getUsername()).details(details).createdAt(Instant.now()).build());
    }

    private AssignmentResponse toResponse(RoleAssignmentEntity entity) {
        return new AssignmentResponse(entity.getId(), entity.getPrincipalId(), entity.getCanonicalRole(), entity.getScopeType(), entity.getTenantId(), entity.getScopeId(), entity.getSource(), entity.getStatus(), entity.getAssignedBy(), entity.getJustification(), entity.getEffectiveAt(), entity.getExpiresAt(), entity.getActivatedAt(), entity.getSuspendedAt(), entity.getRevokedAt(), entity.getExpiredAt(), entity.getSecurityRevision(), entity.getVersion());
    }

    private PermissionGrantResponse toResponse(PermissionGrantEntity entity) {
        return new PermissionGrantResponse(entity.getId(), entity.getPrincipalId(), entity.getCanonicalPermission(), entity.getScopeType(), entity.getTenantId(), entity.getScopeId(), entity.getSource(), entity.getEffect(), entity.getStatus(), entity.getGrantedBy(), entity.getJustification(), entity.getEffectiveAt(), entity.getExpiresAt(), entity.getActivatedAt(), entity.getSuspendedAt(), entity.getRevokedAt(), entity.getExpiredAt(), entity.getSecurityRevision(), entity.getVersion());
    }

    private void publishInvalidation(String kind, Long assignmentId, Long principalId, Long tenantId, long revision, String status) {
        String payload = "{\"assignmentType\":\"" + kind + "\",\"assignmentId\":" + assignmentId
                + ",\"principalId\":" + principalId + ",\"tenantId\":" + (tenantId == null ? "null" : tenantId)
                + ",\"securityRevision\":" + revision + ",\"status\":\"" + status + "\"}";
        outboxEvents.save(ProcessingOutboxEventEntity.builder().eventId(UUID.randomUUID().toString())
                .eventType("IAM_ASSIGNMENT_INVALIDATED").aggregateType("IAM_ASSIGNMENT")
                .aggregateId(kind + ":" + assignmentId).payloadJson(payload).status("PENDING")
                .createdAt(Instant.now()).build());
    }
}
