package com.hyrrapp.common.contract.rolehierarchy;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static com.hyrrapp.common.contract.rolehierarchy.RoleHierarchyModels.*;

@Service
@RequiredArgsConstructor
public class RoleHierarchyService {
    private static final int MAX_RELATIONSHIPS = 256;
    private static final int MAX_DEPTH = 32;

    private final RoleHierarchyDefinitionRepository definitions;
    private final RoleHierarchyAuditRepository audit;
    private final TenantAuthorizationService tenantAuthorization;

    @Transactional
    public DefinitionResponse create(CreateDefinitionRequest request, UserPrincipal principal) {
        authorizeMutation(request.tenantId(), principal);
        RoleHierarchyDefinitionEntity entity = RoleHierarchyDefinitionEntity.builder()
                .tenantId(request.tenantId()).name(request.name().trim()).version(1)
                .status(DefinitionStatus.DRAFT).createdBy(principal.getUsername()).createdAt(Instant.now()).build();
        RoleHierarchyDefinitionEntity saved = Optional.ofNullable(definitions.save(entity)).orElse(entity);
        record(saved, "CREATE_DRAFT", principal, "Draft hierarchy created");
        return toResponse(saved);
    }

    @Transactional
    public DefinitionResponse addRelationship(long definitionId, AddRelationshipRequest request, UserPrincipal principal) {
        RoleHierarchyDefinitionEntity definition = locked(definitionId);
        authorizeMutation(definition.getTenantId(), principal);
        if (definition.getStatus() != DefinitionStatus.DRAFT) throw new BadRequestException("Only draft hierarchies can be changed");
        if (definition.getRelationships().size() >= MAX_RELATIONSHIPS) throw new BadRequestException("Hierarchy relationship limit exceeded");
        String from = canonicalRole(request.inheritingRole());
        String to = canonicalRole(request.inheritedRole());
        if (from.equals(to)) throw new BadRequestException("A role cannot inherit itself");
        RoleHierarchyRelationshipEntity relationship = RoleHierarchyRelationshipEntity.builder()
                .inheritingRole(from).inheritedRole(to).relationshipType(request.relationshipType())
                .scope(normalizeScope(request.scope())).provenance("MODULE_21_API").createdAt(Instant.now()).build();
        definition.addRelationship(relationship);
        List<String> errors = validateGraph(definition.getRelationships());
        if (!errors.isEmpty()) {
            definition.getRelationships().remove(relationship);
            throw new BadRequestException(errors.get(0));
        }
        RoleHierarchyDefinitionEntity saved = Optional.ofNullable(definitions.save(definition)).orElse(definition);
        record(saved, "ADD_RELATIONSHIP", principal, from + " -> " + to);
        return toResponse(saved);
    }

    @Transactional
    public ValidationResponse validate(long definitionId, UserPrincipal principal) {
        RoleHierarchyDefinitionEntity definition = definitions.findById(definitionId)
                .orElseThrow(() -> new BadRequestException("Hierarchy definition was not found"));
        authorizeRead(definition.getTenantId(), principal);
        List<String> errors = validateGraph(definition.getRelationships());
        return new ValidationResponse(errors.isEmpty(), errors);
    }

    @Transactional
    public DefinitionResponse publish(long definitionId, UserPrincipal principal) {
        RoleHierarchyDefinitionEntity definition = locked(definitionId);
        authorizeMutation(definition.getTenantId(), principal);
        if (definition.getStatus() != DefinitionStatus.DRAFT) throw new BadRequestException("Only draft hierarchies can be published");
        List<String> errors = validateGraph(definition.getRelationships());
        if (!errors.isEmpty()) throw new BadRequestException("Hierarchy failed validation: " + errors.get(0));
        definition.setStatus(DefinitionStatus.PUBLISHED);
        definition.setPublishedAt(Instant.now());
        RoleHierarchyDefinitionEntity saved = Optional.ofNullable(definitions.save(definition)).orElse(definition);
        record(saved, "PUBLISH", principal, "Published hierarchy version " + saved.getVersion());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ResolutionResponse resolve(long tenantId, String requestedRole, UserPrincipal principal) {
        authorizeRead(tenantId, principal);
        String root = canonicalRole(requestedRole);
        List<RoleHierarchyDefinitionEntity> sources = new ArrayList<>(definitions.findByTenantIdIsNullAndStatus(DefinitionStatus.PUBLISHED));
        sources.addAll(definitions.findByTenantIdAndStatus(tenantId, DefinitionStatus.PUBLISHED));
        Map<String, Set<String>> graph = new TreeMap<>();
        long version = 0;
        for (RoleHierarchyDefinitionEntity source : sources) {
            version = Math.max(version, source.getVersion());
            for (RoleHierarchyRelationshipEntity edge : source.getRelationships()) {
                if (edge.getRelationshipType() == RelationshipType.PERMISSION_INHERITANCE || edge.getRelationshipType() == RelationshipType.ROLE_COMPOSITION) {
                    graph.computeIfAbsent(edge.getInheritingRole(), ignored -> new TreeSet<>()).add(edge.getInheritedRole());
                }
            }
        }
        List<List<String>> paths = new ArrayList<>();
        collectPaths(root, graph, new ArrayList<>(List.of(root)), paths, new HashSet<>());
        List<String> reachable = paths.stream().map(path -> path.get(path.size() - 1)).filter(role -> !role.equals(root)).distinct().sorted().toList();
        return new ResolutionResponse(root, reachable, paths.stream().filter(path -> path.size() > 1).toList(), version);
    }

    private void collectPaths(String current, Map<String, Set<String>> graph, List<String> path,
                              List<List<String>> paths, Set<String> visiting) {
        if (path.size() > MAX_DEPTH || !visiting.add(current)) return;
        for (String next : graph.getOrDefault(current, Set.of())) {
            if (path.contains(next)) continue;
            List<String> child = new ArrayList<>(path);
            child.add(next);
            paths.add(List.copyOf(child));
            collectPaths(next, graph, child, paths, visiting);
        }
        visiting.remove(current);
    }

    private List<String> validateGraph(List<RoleHierarchyRelationshipEntity> relationships) {
        Map<String, Set<String>> graph = new TreeMap<>();
        for (RoleHierarchyRelationshipEntity edge : relationships) {
            if (edge.getInheritingRole().equals(edge.getInheritedRole())) return List.of("Self-inheritance is not permitted");
            graph.computeIfAbsent(edge.getInheritingRole(), ignored -> new TreeSet<>()).add(edge.getInheritedRole());
        }
        List<String> errors = new ArrayList<>();
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        for (String node : graph.keySet()) if (hasCycle(node, graph, visiting, visited)) {
            errors.add("Circular authorization dependency detected");
            break;
        }
        return List.copyOf(errors);
    }

    private boolean hasCycle(String node, Map<String, Set<String>> graph, Set<String> visiting, Set<String> visited) {
        if (visiting.contains(node)) return true;
        if (!visited.add(node)) return false;
        visiting.add(node);
        for (String child : graph.getOrDefault(node, Set.of())) if (hasCycle(child, graph, visiting, visited)) return true;
        visiting.remove(node);
        return false;
    }

    private String canonicalRole(String raw) {
        if (raw == null || raw.isBlank()) throw new BadRequestException("Role identifier is required");
        String value = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (value.startsWith("CORE_SYSTEM:")) {
            String code = value.substring("CORE_SYSTEM:".length());
            if (Arrays.stream(Role.values()).noneMatch(role -> role.name().equals(code))) throw new BadRequestException("Unknown canonical role identifier");
            return "CORE_SYSTEM:" + code;
        }
        if (value.startsWith("COMPANY:")) {
            String code = value.substring("COMPANY:".length());
            if (Arrays.stream(CompanyRole.values()).noneMatch(role -> role.name().equals(code))) throw new BadRequestException("Unknown canonical role identifier");
            return "COMPANY:" + code;
        }
        boolean system = Arrays.stream(Role.values()).anyMatch(role -> role.name().equals(value));
        boolean company = Arrays.stream(CompanyRole.values()).anyMatch(role -> role.name().equals(value));
        if (system == company) throw new BadRequestException(system ? "Role namespace is required for an ambiguous role" : "Unknown canonical role identifier");
        return system ? "CORE_SYSTEM:" + value : "COMPANY:" + value;
    }

    private String normalizeScope(String scope) { return scope == null || scope.isBlank() ? null : scope.trim(); }
    private RoleHierarchyDefinitionEntity locked(long id) { return definitions.findForUpdate(id).orElseThrow(() -> new BadRequestException("Hierarchy definition was not found")); }

    private void authorizeRead(Long tenantId, UserPrincipal principal) {
        if (tenantId != null) tenantAuthorization.validateTenantAccess(tenantId, principal);
        else if (!isGlobalAdmin(principal)) throw new AccessDeniedException("Global hierarchy access is restricted");
    }

    private void authorizeMutation(Long tenantId, UserPrincipal principal) {
        if (tenantId != null) tenantAuthorization.requireTenantRole(tenantId, principal, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        else if (!isGlobalAdmin(principal)) throw new AccessDeniedException("Global hierarchy administration is restricted");
    }

    private boolean isGlobalAdmin(UserPrincipal principal) {
        return principal != null && principal.getRole() != null && Set.of(Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN).contains(principal.getRole());
    }

    private DefinitionResponse toResponse(RoleHierarchyDefinitionEntity entity) {
        List<RelationshipResponse> relationships = entity.getRelationships().stream()
                .sorted(Comparator.comparing(RoleHierarchyRelationshipEntity::getInheritingRole).thenComparing(RoleHierarchyRelationshipEntity::getInheritedRole))
                .map(edge -> new RelationshipResponse(edge.getId(), edge.getInheritingRole(), edge.getInheritedRole(), edge.getRelationshipType(), edge.getScope(), edge.getProvenance())).toList();
        return new DefinitionResponse(entity.getId(), entity.getTenantId(), entity.getName(), entity.getVersion(), entity.getStatus(), entity.getCreatedAt(), entity.getPublishedAt(), relationships);
    }

    private void record(RoleHierarchyDefinitionEntity definition, String action, UserPrincipal principal, String details) {
        audit.save(RoleHierarchyAuditEntity.builder().definitionId(definition.getId()).tenantId(definition.getTenantId())
                .action(action).actor(principal.getUsername()).details(details).createdAt(Instant.now()).build());
    }
}
