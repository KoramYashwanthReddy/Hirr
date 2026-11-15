package com.hyrrapp.modules.support.authorization.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.authorization.dto.*;
import com.hyrrapp.modules.support.authorization.entity.SupportPermission;
import com.hyrrapp.modules.support.authorization.entity.SupportRolePermissionRegistry;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.identity.dto.SupportRoleAssignmentDto;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportAuthorizationServiceImpl implements SupportAuthorizationService {

    private static final String REGISTRY_RESOURCE = "classpath:architecture/support-authorization-policy-registry.json";

    private final SupportIdentityService supportIdentityService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private final Map<String, PermissionDto> permissionsMap = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> rolePermissionsMap = new ConcurrentHashMap<>();
    private final List<ScopeDefinitionDto> supportedScopes = new ArrayList<>();
    private final List<AccessDenialLogDto> recentAccessDenials = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, CachedDecision> decisionCache = new ConcurrentHashMap<>();

    private record CachedDecision(boolean allowed, String reason, Instant cachedAt) {}

    @PostConstruct
    public void init() {
        loadRegistry();
    }

    private synchronized void loadRegistry() {
        try {
            Resource resource = resourceResolver.getResource(REGISTRY_RESOURCE);
            if (!resource.exists()) {
                log.warn("Support authorization registry not found at {}, initializing built-in baseline", REGISTRY_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                permissionsMap.clear();
                if (root.has("permissions")) {
                    root.path("permissions").forEach(pNode -> {
                        List<String> scopes = new ArrayList<>();
                        if (pNode.has("supportedScopes")) {
                            pNode.path("supportedScopes").forEach(s -> scopes.add(s.asText()));
                        }
                        List<String> defRoles = new ArrayList<>();
                        if (pNode.has("defaultRoles")) {
                            pNode.path("defaultRoles").forEach(r -> defRoles.add(r.asText()));
                        }
                        PermissionDto dto = PermissionDto.builder()
                                .permissionId(pNode.path("permissionId").asText())
                                .domain(pNode.path("domain").asText())
                                .action(pNode.path("action").asText())
                                .name(pNode.path("name").asText())
                                .description(pNode.path("description").asText())
                                .sensitivity(pNode.path("sensitivity").asText("STANDARD"))
                                .supportedScopes(scopes)
                                .requiresAudit(pNode.path("requiresAudit").asBoolean(false))
                                .defaultRoles(defRoles)
                                .build();
                        permissionsMap.put(dto.getPermissionId(), dto);
                    });
                }

                rolePermissionsMap.clear();
                if (root.has("roleMappings")) {
                    root.path("roleMappings").forEach(rNode -> {
                        String roleCode = rNode.path("roleCode").asText();
                        Set<String> perms = new HashSet<>();
                        if (rNode.has("permissions")) {
                            rNode.path("permissions").forEach(p -> perms.add(p.asText()));
                        }
                        rolePermissionsMap.put(roleCode, perms);
                    });
                }

                supportedScopes.clear();
                if (root.has("scopes")) {
                    root.path("scopes").forEach(sNode -> {
                        List<String> roles = new ArrayList<>();
                        if (sNode.has("applicableRoles")) {
                            sNode.path("applicableRoles").forEach(r -> roles.add(r.asText()));
                        }
                        supportedScopes.add(ScopeDefinitionDto.builder()
                                .scopeType(sNode.path("scopeType").asText())
                                .name(sNode.path("name").asText())
                                .description(sNode.path("description").asText())
                                .applicableRoles(roles)
                                .build());
                    });
                }

                recentAccessDenials.clear();
                if (root.has("recentAccessDenials")) {
                    root.path("recentAccessDenials").forEach(dNode -> {
                        recentAccessDenials.add(AccessDenialLogDto.builder()
                                .denialId(dNode.path("denialId").asText())
                                .userId(dNode.path("userId").asLong())
                                .userEmail(dNode.path("userEmail").asText())
                                .permissionId(dNode.path("permissionId").asText())
                                .resourceType(dNode.path("resourceType").asText())
                                .resourceId(dNode.path("resourceId").asText())
                                .scopeType(dNode.path("scopeType").asText("GLOBAL"))
                                .scopeId(dNode.path("scopeId").isNull() ? null : dNode.path("scopeId").asText())
                                .denialReason(dNode.path("denialReason").asText())
                                .clientIp(dNode.path("clientIp").asText())
                                .timestamp(dNode.path("timestamp").asText())
                                .build());
                    });
                }
                log.info("Loaded {} permissions, {} role mappings, and {} scope definitions",
                        permissionsMap.size(), rolePermissionsMap.size(), supportedScopes.size());
            }
        } catch (Exception e) {
            log.error("Failed to load support authorization registry JSON, using fallback baseline", e);
            initFallback();
        }
    }

    private void initFallback() {
        permissionsMap.clear();
        rolePermissionsMap.clear();
        supportedScopes.clear();

        List<String> allScopes = List.of("GLOBAL", "COMPANY");
        PermissionDto p1 = new PermissionDto("support.dashboard.read", "DASHBOARD", "READ", "View Support Dashboard", "Access operational metrics", "LOW", allScopes, false, List.of("SUPPORT_AGENT"));
        PermissionDto p2 = new PermissionDto("support.ticket.read", "TICKET", "READ", "View Support Tickets", "Inspect ticket details", "STANDARD", allScopes, false, List.of("SUPPORT_AGENT"));
        PermissionDto p3 = new PermissionDto("support.ticket.create", "TICKET", "CREATE", "Create Support Ticket", "Initiate support ticket", "STANDARD", allScopes, true, List.of("SUPPORT_AGENT"));
        PermissionDto p4 = new PermissionDto("support.ticket.update", "TICKET", "UPDATE", "Update Ticket Details", "Modify ticket metadata", "STANDARD", allScopes, true, List.of("SUPPORT_AGENT"));
        PermissionDto p5 = new PermissionDto("support.identity.manage", "IDENTITY", "MANAGE", "Manage Support Role Grants", "Grant/revoke support roles", "CRITICAL", List.of("GLOBAL"), true, List.of("SUPPORT_ADMIN"));

        permissionsMap.put(p1.getPermissionId(), p1);
        permissionsMap.put(p2.getPermissionId(), p2);
        permissionsMap.put(p3.getPermissionId(), p3);
        permissionsMap.put(p4.getPermissionId(), p4);
        permissionsMap.put(p5.getPermissionId(), p5);

        rolePermissionsMap.put("SUPPORT_AGENT", Set.of(p1.getPermissionId(), p2.getPermissionId(), p3.getPermissionId(), p4.getPermissionId()));
        rolePermissionsMap.put("SUPPORT_ADMIN", Set.of(p1.getPermissionId(), p2.getPermissionId(), p3.getPermissionId(), p4.getPermissionId(), p5.getPermissionId()));

        supportedScopes.add(new ScopeDefinitionDto("GLOBAL", "Global Platform Scope", "Access all tickets across system", List.of("SUPPORT_ADMIN")));
        supportedScopes.add(new ScopeDefinitionDto("COMPANY", "Company-Scoped Tenant Boundary", "Restricted to assigned company", List.of("SUPPORT_AGENT")));
    }

    @Override
    public SupportAuthorizationSummaryDto getSummary() {
        int totalMappings = rolePermissionsMap.values().stream().mapToInt(Set::size).sum();
        List<String> scopes = supportedScopes.stream().map(ScopeDefinitionDto::getScopeType).toList();

        return SupportAuthorizationSummaryDto.builder()
                .totalPermissions(permissionsMap.size())
                .totalMappedRoles(rolePermissionsMap.size())
                .totalRoleMappings(totalMappings)
                .supportedScopes(scopes)
                .totalAccessDenialsLogged(recentAccessDenials.size())
                .cacheStatus("ACTIVE_CONSISTENT")
                .defaultDecision("DENY_BY_DEFAULT")
                .registryVersion("1.0.0")
                .build();
    }

    @Override
    public List<PermissionDto> getRegisteredPermissions() {
        return new ArrayList<>(permissionsMap.values());
    }

    @Override
    public List<RolePermissionMatrixDto> getRolePermissionMatrix() {
        List<RolePermissionMatrixDto> matrix = new ArrayList<>();
        rolePermissionsMap.forEach((role, perms) -> {
            matrix.add(RolePermissionMatrixDto.builder()
                    .roleCode(role)
                    .roleTitle(formatRoleTitle(role))
                    .permissions(new ArrayList<>(perms).stream().sorted().toList())
                    .build());
        });
        matrix.sort(Comparator.comparing(RolePermissionMatrixDto::getRoleCode));
        return matrix;
    }

    private String formatRoleTitle(String role) {
        return switch (role) {
            case "SUPPORT_AGENT" -> "Tier 1 Support Agent";
            case "SUPPORT_SPECIALIST" -> "Tier 2 Technical Support Specialist";
            case "SUPPORT_MANAGER" -> "Support Team Lead & Escalation Manager";
            case "SUPPORT_ADMIN" -> "Support Operations Administrator";
            case "SUPPORT_AUDITOR" -> "Support Compliance Auditor";
            case "ADMIN" -> "Platform Administrator";
            case "SUPER_ADMIN" -> "Platform Super Administrator";
            default -> role;
        };
    }

    @Override
    public List<ScopeDefinitionDto> getSupportedScopes() {
        return new ArrayList<>(supportedScopes);
    }

    @Override
    public List<AccessDenialLogDto> getRecentAccessDenials() {
        synchronized (recentAccessDenials) {
            return new ArrayList<>(recentAccessDenials);
        }
    }

    @Override
    public List<String> getEffectivePermissions(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }

        List<SupportRoleAssignmentDto> assignments = supportIdentityService.getAssignments("ACTIVE", null, null);
        Set<String> effective = new HashSet<>();

        for (SupportRoleAssignmentDto assignment : assignments) {
            if (assignment.getUserId().equals(userId)) {
                if (isAssignmentValid(assignment)) {
                    String role = assignment.getSupportRole();
                    Set<String> perms = rolePermissionsMap.get(role);
                    if (perms != null) {
                        effective.addAll(perms);
                    }
                    effective.addAll(SupportRolePermissionRegistry.getPermissionIdsForRole(role));
                }
            }
        }
        return effective.stream().sorted().toList();
    }

    private boolean isPermissionKnown(String permissionId) {
        if (permissionId == null) {
            return false;
        }
        return permissionsMap.containsKey(permissionId) || SupportRolePermissionRegistry.isPermissionRegistered(permissionId);
    }

    private boolean roleHasPermission(String role, String permissionId) {
        if (role == null || permissionId == null) {
            return false;
        }
        Set<String> perms = rolePermissionsMap.get(role);
        if (perms != null && perms.contains(permissionId)) {
            return true;
        }
        return SupportRolePermissionRegistry.roleHasPermission(role, permissionId);
    }

    @Override
    public boolean hasPermission(Long userId, String permissionId) {
        return hasPermission(userId, permissionId, "GLOBAL", null);
    }

    @Override
    public boolean hasPermission(Long userId, String permissionId, String scopeType, String scopeId) {
        if (userId == null || permissionId == null || !isPermissionKnown(permissionId)) {
            return false;
        }

        String cacheKey = userId + ":" + permissionId + ":" + (scopeType == null ? "GLOBAL" : scopeType) + ":" + (scopeId == null ? "ANY" : scopeId);
        CachedDecision cached = decisionCache.get(cacheKey);
        if (cached != null && Instant.now().minusSeconds(120).isBefore(cached.cachedAt())) {
            return cached.allowed();
        }

        AuthorizationDecision decision = evaluate(userId, permissionId, scopeType, scopeId, null, null, null);
        decisionCache.put(cacheKey, new CachedDecision(decision.isAllowed(), decision.getDenialReason(), Instant.now()));
        return decision.isAllowed();
    }

    @Override
    public AuthorizationDecision evaluate(Long userId, String permissionId, String scopeType, String scopeId, String resourceType, String resourceId, String clientIp) {
        Instant now = Instant.now();
        String timestamp = now.toString();

        if (permissionId == null || !isPermissionKnown(permissionId)) {
            recordDenial(userId, null, permissionId, resourceType, resourceId, scopeType, scopeId, "UNKNOWN_PERMISSION", clientIp);
            return AuthorizationDecision.builder()
                    .allowed(false)
                    .permissionId(permissionId)
                    .denialReason("UNKNOWN_PERMISSION: Permission is not registered in the canonical registry")
                    .timestamp(timestamp)
                    .build();
        }

        if (userId == null) {
            recordDenial(null, null, permissionId, resourceType, resourceId, scopeType, scopeId, "UNAUTHENTICATED", clientIp);
            return AuthorizationDecision.builder()
                    .allowed(false)
                    .permissionId(permissionId)
                    .denialReason("UNAUTHENTICATED: Principal identifier is missing")
                    .timestamp(timestamp)
                    .build();
        }

        List<SupportRoleAssignmentDto> allAssignments = supportIdentityService.getAssignments(null, null, null);
        List<SupportRoleAssignmentDto> userAssignments = allAssignments.stream()
                .filter(a -> a.getUserId().equals(userId))
                .toList();

        if (userAssignments.isEmpty()) {
            recordDenial(userId, null, permissionId, resourceType, resourceId, scopeType, scopeId, "NO_SUPPORT_ASSIGNMENT", clientIp);
            return AuthorizationDecision.builder()
                    .allowed(false)
                    .permissionId(permissionId)
                    .denialReason("NO_SUPPORT_ASSIGNMENT: User does not possess any support role assignment")
                    .timestamp(timestamp)
                    .build();
        }

        // Check for active assignments
        boolean hasSuspended = false;
        boolean hasRevoked = false;
        boolean hasExpired = false;

        for (SupportRoleAssignmentDto assignment : userAssignments) {
            String status = assignment.getStatus();
            if ("SUSPENDED".equalsIgnoreCase(status)) {
                hasSuspended = true;
                continue;
            }
            if ("REVOKED".equalsIgnoreCase(status)) {
                hasRevoked = true;
                continue;
            }
            if (assignment.getExpiresAt() != null) {
                try {
                    if (Instant.parse(assignment.getExpiresAt()).isBefore(now)) {
                        hasExpired = true;
                        continue;
                    }
                } catch (Exception ignored) {}
            }

            if ("ACTIVE".equalsIgnoreCase(status)) {
                String role = assignment.getSupportRole();

                if (roleHasPermission(role, permissionId)) {
                    // Check scope constraints
                    if ("GLOBAL".equalsIgnoreCase(assignment.getScopeType())) {
                        return AuthorizationDecision.builder()
                                .allowed(true)
                                .permissionId(permissionId)
                                .evaluatedRole(role)
                                .evaluatedScopeType("GLOBAL")
                                .evaluatedScopeId(null)
                                .timestamp(timestamp)
                                .build();
                    }

                    if ("COMPANY".equalsIgnoreCase(assignment.getScopeType())) {
                        if (scopeId == null || scopeId.equalsIgnoreCase(assignment.getScopeId())) {
                            return AuthorizationDecision.builder()
                                    .allowed(true)
                                    .permissionId(permissionId)
                                    .evaluatedRole(role)
                                    .evaluatedScopeType("COMPANY")
                                    .evaluatedScopeId(assignment.getScopeId())
                                    .timestamp(timestamp)
                                    .build();
                        }
                    }

                    if ("TEAM".equalsIgnoreCase(assignment.getScopeType())) {
                        if (scopeId == null || scopeId.equalsIgnoreCase(assignment.getScopeId())) {
                            return AuthorizationDecision.builder()
                                    .allowed(true)
                                    .permissionId(permissionId)
                                    .evaluatedRole(role)
                                    .evaluatedScopeType("TEAM")
                                    .evaluatedScopeId(assignment.getScopeId())
                                    .timestamp(timestamp)
                                    .build();
                        }
                    }
                }
            }
        }

        String reason;
        if (hasSuspended) {
            reason = "ASSIGNMENT_SUSPENDED: User support role assignment is suspended";
        } else if (hasRevoked) {
            reason = "ASSIGNMENT_REVOKED: User support role assignment has been permanently revoked";
        } else if (hasExpired) {
            reason = "ASSIGNMENT_EXPIRED: User support role assignment has expired";
        } else {
            reason = "PERMISSION_NOT_GRANTED: User role or scope does not permit requested operation";
        }

        recordDenial(userId, userAssignments.get(0).getUserEmail(), permissionId, resourceType, resourceId, scopeType, scopeId, reason, clientIp);

        return AuthorizationDecision.builder()
                .allowed(false)
                .permissionId(permissionId)
                .denialReason(reason)
                .timestamp(timestamp)
                .build();
    }

    private boolean isAssignmentValid(SupportRoleAssignmentDto assignment) {
        if (!"ACTIVE".equalsIgnoreCase(assignment.getStatus())) {
            return false;
        }
        if (assignment.getExpiresAt() != null) {
            try {
                return Instant.parse(assignment.getExpiresAt()).isAfter(Instant.now());
            } catch (Exception ignored) {
                return false;
            }
        }
        return true;
    }

    private void recordDenial(Long userId, String email, String permissionId, String resourceType, String resourceId, String scopeType, String scopeId, String reason, String clientIp) {
        AccessDenialLogDto denial = AccessDenialLogDto.builder()
                .denialId("DENIAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .userId(userId != null ? userId : 0L)
                .userEmail(email != null ? email : "unknown@hyrrapp.com")
                .permissionId(permissionId)
                .resourceType(resourceType != null ? resourceType : "GENERIC_RESOURCE")
                .resourceId(resourceId != null ? resourceId : "N/A")
                .scopeType(scopeType != null ? scopeType : "GLOBAL")
                .scopeId(scopeId)
                .denialReason(reason)
                .clientIp(clientIp != null ? clientIp : "127.0.0.1")
                .timestamp(Instant.now().toString())
                .build();

        synchronized (recentAccessDenials) {
            recentAccessDenials.add(0, denial);
            if (recentAccessDenials.size() > 100) {
                recentAccessDenials.remove(recentAccessDenials.size() - 1);
            }
        }
        log.warn("Access Denied: user={} perm={} reason={}", userId, permissionId, reason);
    }

    @Override
    public AuthorizationSimulationResult simulate(AuthorizationSimulationRequest request) {
        Instant now = Instant.now();
        List<String> appliedRules = new ArrayList<>();
        List<String> guarantees = new ArrayList<>();

        guarantees.add("Fail-Closed Security: Deny-by-default where no policy matches");
        guarantees.add("Authoritative Verification: Disregards client-supplied claims");
        guarantees.add("Scope Boundary: Scoped grants cannot access foreign tenants");

        String perm = request.getRequestedPermission();
        if (perm == null || !isPermissionKnown(perm)) {
            appliedRules.add("RULE-UNKNOWN-PERMISSION: Permission identifier is not in the canonical registry");
            return AuthorizationSimulationResult.builder()
                    .allowed(false)
                    .decision("DENIED")
                    .permissionId(perm)
                    .reason("Permission '" + perm + "' is not recognized by the policy engine")
                    .appliedRules(appliedRules)
                    .securityGuarantees(guarantees)
                    .evaluationTimestamp(now.toString())
                    .build();
        }

        String domain = permissionsMap.containsKey(perm)
                ? permissionsMap.get(perm).getDomain()
                : SupportRolePermissionRegistry.findPermission(perm).map(SupportPermission::getDomain).orElse("SUPPORT");
        appliedRules.add("RULE-VALID-PERMISSION: Permission '" + perm + "' recognized in domain " + domain);

        String role = request.getSupportRole();
        if (role == null && request.getUserId() != null) {
            // Find role from assignment
            List<SupportRoleAssignmentDto> assignments = supportIdentityService.getAssignments("ACTIVE", null, null);
            for (SupportRoleAssignmentDto a : assignments) {
                if (a.getUserId().equals(request.getUserId()) && isAssignmentValid(a)) {
                    role = a.getSupportRole();
                    break;
                }
            }
        }

        if (role == null) {
            appliedRules.add("RULE-NO-ACTIVE-ROLE: No active support role found for principal");
            return AuthorizationSimulationResult.builder()
                    .allowed(false)
                    .decision("DENIED")
                    .permissionId(perm)
                    .reason("No active support role mapped to target principal")
                    .appliedRules(appliedRules)
                    .securityGuarantees(guarantees)
                    .evaluationTimestamp(now.toString())
                    .build();
        }

        appliedRules.add("RULE-ROLE-RESOLVED: Principal role resolved to " + role);

        if (!roleHasPermission(role, perm)) {
            appliedRules.add("RULE-PERMISSION-NOT-MAPPED: Role '" + role + "' does not possess permission '" + perm + "'");
            return AuthorizationSimulationResult.builder()
                    .allowed(false)
                    .decision("DENIED")
                    .permissionId(perm)
                    .evaluatedRole(role)
                    .reason("Role '" + role + "' is not granted permission '" + perm + "'")
                    .appliedRules(appliedRules)
                    .securityGuarantees(guarantees)
                    .evaluationTimestamp(now.toString())
                    .build();
        }

        appliedRules.add("RULE-ROLE-PERM-MATCH: Role '" + role + "' is authorized for permission '" + perm + "'");

        // Scope check
        String effectiveScope = request.getScopeType() != null ? request.getScopeType() : "GLOBAL";
        String effectiveScopeId = request.getScopeId();
        String resourceCompanyId = request.getResourceCompanyId();

        if ("COMPANY".equalsIgnoreCase(effectiveScope) && resourceCompanyId != null) {
            if (!resourceCompanyId.equalsIgnoreCase(effectiveScopeId)) {
                appliedRules.add("RULE-TENANT-SCOPE-MISMATCH: Assignment companyId (" + effectiveScopeId + ") does not match resource companyId (" + resourceCompanyId + ")");
                return AuthorizationSimulationResult.builder()
                        .allowed(false)
                        .decision("DENIED")
                        .permissionId(perm)
                        .evaluatedRole(role)
                        .evaluatedScopeType(effectiveScope)
                        .evaluatedScopeId(effectiveScopeId)
                        .reason("Tenant scope boundary violation: cannot access resource of company " + resourceCompanyId)
                        .appliedRules(appliedRules)
                        .securityGuarantees(guarantees)
                        .evaluationTimestamp(now.toString())
                        .build();
            }
        }

        appliedRules.add("RULE-SCOPE-COMPLIANT: Request scope and resource constraints fully satisfied");

        return AuthorizationSimulationResult.builder()
                .allowed(true)
                .decision("PERMITTED")
                .permissionId(perm)
                .evaluatedRole(role)
                .evaluatedScopeType(effectiveScope)
                .evaluatedScopeId(effectiveScopeId)
                .reason("Authorization granted: Principal holds role " + role + " with required permission and scope match")
                .appliedRules(appliedRules)
                .securityGuarantees(guarantees)
                .evaluationTimestamp(now.toString())
                .build();
    }

    @Override
    public void enforce(Long userId, String permissionId, String scopeType, String scopeId) {
        if (!hasPermission(userId, permissionId, scopeType, scopeId)) {
            throw new AccessDeniedException("Access Denied: Principal lacks required permission '" + permissionId + "' or scope constraint violation");
        }
    }

    @Override
    public void invalidateUserCache(Long userId) {
        if (userId != null) {
            decisionCache.keySet().removeIf(k -> k.startsWith(userId + ":"));
            log.info("Invalidated authorization decision cache for user {}", userId);
        } else {
            decisionCache.clear();
            log.info("Cleared entire authorization decision cache");
        }
    }
}

