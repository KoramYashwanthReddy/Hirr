package com.hyrrapp.common.iam.matrix;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static com.hyrrapp.common.iam.matrix.IamMatrixModels.*;

@Service
@RequiredArgsConstructor
public class IamRoleHierarchyExplorerService {

    private static final int MAX_BOUNDED_DEPTH = 16;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final JdbcTemplate jdbcTemplate;
    private final RoleRegistryService roleRegistryService;
    private final IamAdminSecurityService securityService;
    private final IamPermissionCatalogService catalogService;
    private final IamM52RolePermissionMappingRepository mappingRepository;
    private final IamM52MappingChangeRequestRepository changeRequestRepository;

    @Transactional(readOnly = true)
    public RoleHierarchyGraphResponse getHierarchyGraph(
            Long tenantId,
            String rootRole,
            int maxDepth,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        int boundedDepth = Math.min(MAX_BOUNDED_DEPTH, Math.max(1, maxDepth));

        List<HierarchyEdge> allEdges = loadPublishedAndDraftEdges(tenantId);
        Map<String, List<String>> parentsByRole = new LinkedHashMap<>();
        Map<String, List<String>> childrenByRole = new LinkedHashMap<>();
        for (HierarchyEdge edge : allEdges) {
            parentsByRole.computeIfAbsent(edge.inheritingRole(), k -> new ArrayList<>()).add(edge.inheritedRole());
            childrenByRole.computeIfAbsent(edge.inheritedRole(), k -> new ArrayList<>()).add(edge.inheritingRole());
        }

        Set<String> allRoleIds = new LinkedHashSet<>();
        for (RoleRegistryDtos.RoleDefinition def : roleRegistryService.definitions()) {
            allRoleIds.add(def.canonicalId());
        }
        allRoleIds.addAll(parentsByRole.keySet());
        allRoleIds.addAll(childrenByRole.keySet());

        boolean hasCycle = detectCycle(parentsByRole);
        List<String> warnings = new ArrayList<>();
        if (hasCycle) {
            warnings.add("Circular role inheritance detected in hierarchy definitions.");
        }

        Map<String, Long> directPermCount = computeDirectPermissionCounts();
        List<HierarchyNode> nodes = new ArrayList<>();
        boolean truncated = false;

        if (rootRole != null && !rootRole.isBlank()) {
            String start = rootRole.trim().toUpperCase(Locale.ROOT);
            Set<String> visited = new LinkedHashSet<>();
            Queue<Map.Entry<String, Integer>> queue = new ArrayDeque<>();
            queue.add(Map.entry(start, 0));
            while (!queue.isEmpty()) {
                var current = queue.poll();
                String roleId = current.getKey();
                int depth = current.getValue();
                if (!visited.add(roleId)) {
                    continue;
                }
                List<String> parents = parentsByRole.getOrDefault(roleId, List.of());
                List<String> children = childrenByRole.getOrDefault(roleId, List.of());
                nodes.add(buildNode(roleId, depth, parents, children, directPermCount, parentsByRole));
                if (depth < boundedDepth) {
                    for (String p : parents) {
                        if (!visited.contains(p)) {
                            queue.add(Map.entry(p, depth + 1));
                        }
                    }
                    for (String c : children) {
                        if (!visited.contains(c)) {
                            queue.add(Map.entry(c, depth + 1));
                        }
                    }
                } else if (!parents.isEmpty() || !children.isEmpty()) {
                    truncated = true;
                }
            }
        } else {
            for (String roleId : allRoleIds) {
                List<String> parents = parentsByRole.getOrDefault(roleId, List.of());
                List<String> children = childrenByRole.getOrDefault(roleId, List.of());
                nodes.add(buildNode(roleId, 0, parents, children, directPermCount, parentsByRole));
            }
        }

        return new RoleHierarchyGraphResponse(
                rootRole,
                boundedDepth,
                truncated,
                hasCycle,
                warnings,
                nodes,
                allEdges
        );
    }

    @Transactional(readOnly = true)
    public RoleHierarchyComparison compareHierarchies(
            String leftRole,
            String rightRole,
            Long tenantId,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        List<HierarchyEdge> edges = loadPublishedAndDraftEdges(tenantId);
        Map<String, List<String>> parentsByRole = new HashMap<>();
        for (HierarchyEdge e : edges) {
            parentsByRole.computeIfAbsent(e.inheritingRole(), k -> new ArrayList<>()).add(e.inheritedRole());
        }

        Set<String> leftAncestors = collectAncestors(leftRole, parentsByRole);
        Set<String> rightAncestors = collectAncestors(rightRole, parentsByRole);
        List<String> shared = leftAncestors.stream().filter(rightAncestors::contains).sorted().toList();

        List<String> leftDirect = directPermissionsForRole(leftRole);
        List<String> rightDirect = directPermissionsForRole(rightRole);
        List<String> leftInherited = leftAncestors.stream().flatMap(r -> directPermissionsForRole(r).stream()).distinct().sorted().toList();
        List<String> rightInherited = rightAncestors.stream().flatMap(r -> directPermissionsForRole(r).stream()).distinct().sorted().toList();

        return new RoleHierarchyComparison(
                leftRole,
                rightRole,
                leftAncestors.stream().sorted().toList(),
                rightAncestors.stream().sorted().toList(),
                shared,
                leftDirect,
                rightDirect,
                leftInherited,
                rightInherited
        );
    }

    @Transactional
    public MatrixChangeRequestResponse submitHierarchyChangeRequest(
            HierarchyChangeRequest request,
            UserPrincipal actor
    ) {
        securityService.revalidateForMutation(request.tenantId(), actor);
        String from = request.inheritingRole().trim().toUpperCase(Locale.ROOT);
        String to = request.inheritedRole().trim().toUpperCase(Locale.ROOT);
        if (from.equals(to)) {
            throw new BadRequestException("Circular self-inheritance is prohibited: " + from);
        }

        // Reject circular dependency before persisting request
        List<HierarchyEdge> existingEdges = loadPublishedAndDraftEdges(request.tenantId());
        Map<String, List<String>> graph = new HashMap<>();
        for (HierarchyEdge e : existingEdges) {
            graph.computeIfAbsent(e.inheritingRole(), k -> new ArrayList<>()).add(e.inheritedRole());
        }
        graph.computeIfAbsent(from, k -> new ArrayList<>()).add(to);
        if (detectCycle(graph)) {
            throw new BadRequestException("Proposed hierarchy edge introduces a circular dependency: " + from + " -> " + to);
        }

        IamM52MappingChangeRequestEntity saved = changeRequestRepository.save(
                IamM52MappingChangeRequestEntity.builder()
                        .requestCode("IAM-M52-H-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .requestKind(ChangeRequestKind.HIERARCHY_CHANGE)
                        .tenantId(request.tenantId())
                        .scopeType(request.tenantId() == null ? "PLATFORM" : "COMPANY")
                        .targetIdentifier(from + " -> " + to)
                        .payloadJson(toJson(request))
                        .impactSummary("Proposed hierarchy inheritance " + from + " inherits " + to + " (" + request.relationshipType() + ")")
                        .justification(request.justification())
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .publishedState("NOT_PUBLISHED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(ChangeRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(request.correlationId())
                        .build()
        );

        catalogService.recordAudit(actor, request.tenantId(), "HIERARCHY_CHANGE_REQUESTED", "ROLE_HIERARCHY", from + "->" + to, "SUCCESS", request.justification(), request.correlationId());
        return catalogService.toRequestResponse(saved);
    }

    public Set<String> collectAncestors(String roleId, Map<String, List<String>> parentsByRole) {
        Set<String> ancestors = new LinkedHashSet<>();
        Deque<String> stack = new ArrayDeque<>(parentsByRole.getOrDefault(roleId, List.of()));
        while (!stack.isEmpty()) {
            String next = stack.pop();
            if (ancestors.add(next)) {
                for (String p : parentsByRole.getOrDefault(next, List.of())) {
                    if (!ancestors.contains(p)) {
                        stack.push(p);
                    }
                }
            }
        }
        return ancestors;
    }

    public Map<String, List<String>> loadParentMap(Long tenantId) {
        Map<String, List<String>> parentsByRole = new HashMap<>();
        for (HierarchyEdge e : loadPublishedAndDraftEdges(tenantId)) {
            parentsByRole.computeIfAbsent(e.inheritingRole(), k -> new ArrayList<>()).add(e.inheritedRole());
        }
        return parentsByRole;
    }

    private HierarchyNode buildNode(
            String roleId,
            int depth,
            List<String> parents,
            List<String> children,
            Map<String, Long> directPermCount,
            Map<String, List<String>> parentsByRole
    ) {
        String code = roleId.contains(":") ? roleId.substring(roleId.indexOf(':') + 1) : roleId;
        boolean protectedRole = securityService.isReservedRoleCode(code);
        Set<String> ancestors = collectAncestors(roleId, parentsByRole);
        long inheritedCount = ancestors.stream().mapToLong(a -> directPermCount.getOrDefault(a, 0L)).sum();
        return new HierarchyNode(
                roleId,
                roleId,
                depth,
                protectedRole,
                parents.size() > 1,
                parents,
                children,
                directPermCount.getOrDefault(roleId, 0L),
                inheritedCount
        );
    }

    private List<HierarchyEdge> loadPublishedAndDraftEdges(Long tenantId) {
        try {
            List<Map<String, Object>> rows = tenantId == null
                    ? jdbcTemplate.queryForList(
                    """
                    SELECT r.inheriting_role, r.inherited_role, r.relationship_type, r.scope
                    FROM role_hierarchy_relationships r
                    JOIN role_hierarchy_definitions d ON d.id = r.definition_id
                    WHERE d.status IN ('PUBLISHED', 'DRAFT')
                    ORDER BY r.id ASC
                    """)
                    : jdbcTemplate.queryForList(
                    """
                    SELECT r.inheriting_role, r.inherited_role, r.relationship_type, r.scope
                    FROM role_hierarchy_relationships r
                    JOIN role_hierarchy_definitions d ON d.id = r.definition_id
                    WHERE (d.tenant_id IS NULL OR d.tenant_id = ?) AND d.status IN ('PUBLISHED', 'DRAFT')
                    ORDER BY r.id ASC
                    """, tenantId);
            return rows.stream().map(r -> new HierarchyEdge(
                    String.valueOf(r.get("inheriting_role")),
                    String.valueOf(r.get("inherited_role")),
                    String.valueOf(r.get("relationship_type")),
                    r.get("scope") != null ? String.valueOf(r.get("scope")) : "GLOBAL"
            )).toList();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private boolean detectCycle(Map<String, List<String>> graph) {
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        for (String node : graph.keySet()) {
            if (dfsCycle(node, graph, visiting, visited)) {
                return true;
            }
        }
        return false;
    }

    private boolean dfsCycle(String node, Map<String, List<String>> graph, Set<String> visiting, Set<String> visited) {
        if (visited.contains(node)) return false;
        if (!visiting.add(node)) return true;
        for (String next : graph.getOrDefault(node, List.of())) {
            if (dfsCycle(next, graph, visiting, visited)) {
                return true;
            }
        }
        visiting.remove(node);
        visited.add(node);
        return false;
    }

    private Map<String, Long> computeDirectPermissionCounts() {
        Map<String, Long> counts = new HashMap<>();
        try {
            for (IamM52RolePermissionMappingEntity m : mappingRepository.findAll()) {
                if ("ALLOW".equalsIgnoreCase(m.getMappingEffect())) {
                    counts.merge(m.getCanonicalRoleId(), 1L, Long::sum);
                }
            }
        } catch (Exception ignored) {
            // Empty in slice tests
        }
        return counts;
    }

    private List<String> directPermissionsForRole(String roleId) {
        try {
            return mappingRepository.findByCanonicalRoleId(roleId).stream()
                    .filter(m -> "ALLOW".equalsIgnoreCase(m.getMappingEffect()))
                    .map(IamM52RolePermissionMappingEntity::getPermissionKey)
                    .distinct()
                    .sorted()
                    .toList();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
