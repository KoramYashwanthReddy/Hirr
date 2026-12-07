package com.hyrrapp.common.iam.matrix;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

import static com.hyrrapp.common.iam.matrix.IamMatrixModels.*;

@Service
@RequiredArgsConstructor
public class IamRolePermissionMatrixService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final IamAdminSecurityService securityService;
    private final IamPermissionCatalogService catalogService;
    private final IamRoleHierarchyExplorerService hierarchyService;
    private final RoleRegistryService roleRegistryService;
    private final IamM52RolePermissionMappingRepository mappingRepository;
    private final IamM52MappingChangeRequestRepository changeRequestRepository;

    @Transactional(readOnly = true)
    public RolePermissionMatrixResponse getMatrix(
            Long tenantId,
            String domain,
            String search,
            List<String> roleFilter,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(50, Math.max(1, size));

        List<String> roles = resolveMatrixRoles(roleFilter);
        PageResponse<PermissionCatalogItem> permPage = catalogService.listPermissions(
                tenantId, search, domain, null, null, null, null, null, null, null, safePage, safeSize, actor
        );

        Map<String, IamM52RolePermissionMappingEntity> directMap = loadMappingsIndex(tenantId);
        Map<String, List<String>> parentMap = hierarchyService.loadParentMap(tenantId);

        List<MatrixPermissionRow> rows = new ArrayList<>();
        for (PermissionCatalogItem perm : permPage.getContent()) {
            Map<String, MatrixCell> cells = new LinkedHashMap<>();
            for (String roleId : roles) {
                cells.put(roleId, resolveMatrixCell(roleId, perm, directMap, parentMap));
            }
            rows.add(new MatrixPermissionRow(
                    perm.permissionKey(),
                    perm.domain(),
                    perm.namespace(),
                    perm.resource(),
                    perm.action(),
                    perm.protectedPermission(),
                    perm.nonDelegable(),
                    cells
            ));
        }

        return new RolePermissionMatrixResponse(
                roles,
                rows,
                permPage.getPage(),
                permPage.getSize(),
                permPage.getTotalElements(),
                permPage.getTotalPages(),
                "Configured mappings are governance proposals only; effective enforcement remains NO-GO until IAM-R1..IAM-R6 close.",
                true
        );
    }

    @Transactional(readOnly = true)
    public RoleToRoleComparison compareRoles(String leftRole, String rightRole, Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        Map<String, IamM52RolePermissionMappingEntity> directMap = loadMappingsIndex(tenantId);
        Map<String, List<String>> parentMap = hierarchyService.loadParentMap(tenantId);
        List<PermissionCatalogItem> perms = catalogService.buildCatalogItems();

        List<String> onlyLeft = new ArrayList<>();
        List<String> onlyRight = new ArrayList<>();
        List<String> shared = new ArrayList<>();
        List<String> explicitDenies = new ArrayList<>();

        for (PermissionCatalogItem p : perms) {
            MatrixCell leftCell = resolveMatrixCell(leftRole, p, directMap, parentMap);
            MatrixCell rightCell = resolveMatrixCell(rightRole, p, directMap, parentMap);
            boolean leftAllowed = leftCell.state() == MatrixCellState.DIRECT_ALLOW || leftCell.state() == MatrixCellState.INHERITED_ALLOW;
            boolean rightAllowed = rightCell.state() == MatrixCellState.DIRECT_ALLOW || rightCell.state() == MatrixCellState.INHERITED_ALLOW;

            if (leftCell.state() == MatrixCellState.EXPLICIT_DENY || rightCell.state() == MatrixCellState.EXPLICIT_DENY) {
                explicitDenies.add(p.permissionKey());
            }
            if (leftAllowed && rightAllowed) {
                shared.add(p.permissionKey());
            } else if (leftAllowed) {
                onlyLeft.add(p.permissionKey());
            } else if (rightAllowed) {
                onlyRight.add(p.permissionKey());
            }
        }

        return new RoleToRoleComparison(leftRole, rightRole, onlyLeft, onlyRight, shared, explicitDenies);
    }

    @Transactional(readOnly = true)
    public MappingImpactPreview previewBulkMappingImpact(
            BulkMappingChangeRequest request,
            UserPrincipal actor
    ) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new BadRequestException("Matrix proposal must contain at least one mapping");
        }
        securityService.requireReadAccess(request.tenantId(), actor);
        int blockedProtected = 0;
        List<String> warnings = new ArrayList<>();
        List<String> blockers = new ArrayList<>();
        Set<String> knownRoles = new HashSet<>();
        roleRegistryService.definitions().forEach(r -> knownRoles.add(r.canonicalId().toUpperCase(Locale.ROOT)));
        Set<String> knownPermissions = new HashSet<>();
        catalogService.buildCatalogItems().forEach(p -> knownPermissions.add(p.permissionKey().toLowerCase(Locale.ROOT)));
        Set<String> seen = new HashSet<>();

        for (MappingProposalItem item : request.items()) {
            if (item == null || item.canonicalRoleId() == null || item.permissionKey() == null
                    || item.mappingEffect() == null) {
                blockers.add("Mapping item is incomplete");
                continue;
            }
            String roleId = item.canonicalRoleId().trim();
            String permissionKey = item.permissionKey().trim();
            if (!knownRoles.contains(roleId.toUpperCase(Locale.ROOT))) blockers.add("Unknown canonical role: " + roleId);
            if (!knownPermissions.contains(permissionKey.toLowerCase(Locale.ROOT))) blockers.add("Unknown permission: " + permissionKey);
            if (!"ALLOW".equalsIgnoreCase(item.mappingEffect()) && !"EXPLICIT_DENY".equalsIgnoreCase(item.mappingEffect())) {
                blockers.add("Unsupported mapping effect: " + item.mappingEffect());
            }
            if (item.conditionalExpression() != null && !item.conditionalExpression().isBlank()) {
                blockers.add("Conditional expressions require a verified evaluator");
            }
            if (!seen.add(key(roleId, permissionKey))) blockers.add("Duplicate role-permission mapping: " + roleId + " -> " + permissionKey);
            String roleCode = item.canonicalRoleId().contains(":")
                    ? item.canonicalRoleId().substring(item.canonicalRoleId().indexOf(':') + 1)
                    : item.canonicalRoleId();
            if (catalogService.isProtectedPermissionKey(item.permissionKey()) || securityService.isReservedRoleCode(roleCode)) {
                blockedProtected++;
                blockers.add("Protected permission or reserved role restricted: " + item.canonicalRoleId() + " -> " + item.permissionKey());
            }
            if ("EXPLICIT_DENY".equalsIgnoreCase(item.mappingEffect())) {
                warnings.add("EXPLICIT_DENY will override inherited allows for " + item.canonicalRoleId() + " on " + item.permissionKey());
            }
        }

        return new MappingImpactPreview(
                request.items().size(),
                blockedProtected,
                0,
                0,
                true,
                warnings,
                blockers
        );
    }

    @Transactional
    public MatrixChangeRequestResponse submitBulkMappingRequest(
            BulkMappingChangeRequest request,
            UserPrincipal actor
    ) {
        securityService.revalidateForMutation(request.tenantId(), actor);
        MappingImpactPreview impact = previewBulkMappingImpact(request, actor);
        if (impact.blockedProtectedCount() > 0) {
            throw new AccessDeniedException("Protected permission or reserved role mapping changes are prohibited");
        }
        if (!impact.blockers().isEmpty()) {
            throw new BadRequestException("Invalid matrix proposal: " + String.join("; ", impact.blockers()));
        }

        IamM52MappingChangeRequestEntity saved = changeRequestRepository.save(
                IamM52MappingChangeRequestEntity.builder()
                        .requestCode("IAM-M52-M-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .requestKind(ChangeRequestKind.BULK_MATRIX_MAPPING)
                        .tenantId(request.tenantId())
                        .scopeType(request.tenantId() == null ? "PLATFORM" : "COMPANY")
                        .targetIdentifier("BULK_" + request.items().size() + "_MAPPINGS")
                        .payloadJson(toJson(request.items()))
                        .impactSummary("Bulk matrix proposal for " + request.items().size() + " role-permission mapping(s)")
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

        catalogService.recordAudit(actor, request.tenantId(), "BULK_MAPPING_REQUESTED", "ROLE_PERMISSION_MATRIX", saved.getRequestCode(), "SUCCESS", request.justification(), request.correlationId());
        return catalogService.toRequestResponse(saved);
    }

    @Transactional
    public MatrixChangeRequestResponse decideChangeRequest(
            long requestId,
            MatrixDecisionRequest request,
            UserPrincipal actor
    ) {
        IamM52MappingChangeRequestEntity entity = changeRequestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Matrix change request not found: " + requestId));
        securityService.revalidateForMutation(entity.getTenantId(), actor);

        if (entity.getVersion() != request.expectedVersion()) {
            throw new BadRequestException("Stale matrix change request version");
        }
        if (entity.getStatus() != ChangeRequestStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Matrix change request is no longer pending approval");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId())) {
            throw new AccessDeniedException("Self-approval of matrix change request is prohibited");
        }

        entity.setApproverId(actor.getId());
        entity.setDecisionReason(request.reason());
        entity.setApprovedAt(Instant.now());
        if (request.approve()) {
            entity.setApprovedState("APPROVED");
            entity.setStatus(ChangeRequestStatus.APPROVED);
        } else {
            entity.setApprovedState("REJECTED");
            entity.setStatus(ChangeRequestStatus.REJECTED);
        }
        IamM52MappingChangeRequestEntity saved = changeRequestRepository.save(entity);
        catalogService.recordAudit(actor, entity.getTenantId(), request.approve() ? "MATRIX_REQUEST_APPROVED" : "MATRIX_REQUEST_REJECTED", "MATRIX_CHANGE_REQUEST", entity.getRequestCode(), "SUCCESS", request.reason(), request.correlationId());
        return catalogService.toRequestResponse(saved);
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public MatrixChangeRequestResponse publishChangeRequest(
            long requestId,
            MatrixPublishRequest request,
            UserPrincipal actor
    ) {
        IamM52MappingChangeRequestEntity entity = changeRequestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Matrix change request not found: " + requestId));
        securityService.revalidateForMutation(entity.getTenantId(), actor);

        if (entity.getVersion() != request.expectedVersion()) {
            throw new BadRequestException("Stale matrix change request version");
        }
        if (entity.getStatus() != ChangeRequestStatus.APPROVED) {
            throw new BadRequestException("Matrix change request must be approved before publishing");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId()) || Objects.equals(entity.getApproverId(), actor.getId())) {
            throw new AccessDeniedException("Publishing requires an independent operator distinct from requester and approver");
        }

        // Modules 16-17 role-permission authority remains NO-GO: fail closed on publish/activation.
        entity.setExecutorId(actor.getId());
        entity.setPublishedState("BLOCKED");
        entity.setEffectiveState("NOT_EFFECTIVE");
        entity.setStatus(ChangeRequestStatus.EXECUTION_BLOCKED);
        entity.setExecutionBlockerReason("NO-GO: Role-permission authority persistence (Modules 16-17) and IAM-R1..IAM-R6 remain blocked.");
        changeRequestRepository.save(entity);

        catalogService.recordAudit(actor, entity.getTenantId(), "MATRIX_REQUEST_PUBLISH_BLOCKED", "MATRIX_CHANGE_REQUEST", entity.getRequestCode(), "BLOCKED", entity.getExecutionBlockerReason(), request.correlationId());
        throw new AccessDeniedException(entity.getExecutionBlockerReason());
    }

    @Transactional(readOnly = true)
    public PageResponse<MatrixChangeRequestResponse> listChangeRequests(
            Long tenantId,
            ChangeRequestStatus status,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        var res = changeRequestRepository.findFiltered(tenantId, status, PageRequest.of(safePage, safeSize));
        return PageResponse.<MatrixChangeRequestResponse>builder()
                .content(res.getContent().stream().map(catalogService::toRequestResponse).toList())
                .page(res.getNumber())
                .size(res.getSize())
                .totalElements(res.getTotalElements())
                .totalPages(res.getTotalPages())
                .first(res.isFirst())
                .last(res.isLast())
                .build();
    }

    @Transactional(readOnly = true)
    public String exportMatrixCsv(Long tenantId, String domain, List<String> roleFilter, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        RolePermissionMatrixResponse matrix = getMatrix(tenantId, domain, null, roleFilter, 0, 50, actor);
        StringBuilder sb = new StringBuilder();
        sb.append("permission_key,domain,protected");
        for (String role : matrix.roles()) {
            sb.append(',').append(csv(role));
        }
        sb.append('\n');
        for (int page = 0; page < matrix.totalPages(); page++) {
            RolePermissionMatrixResponse current = page == 0 ? matrix : getMatrix(tenantId, domain, null, roleFilter, page, 50, actor);
            for (MatrixPermissionRow row : current.rows()) {
                sb.append(csv(row.permissionKey())).append(',').append(csv(row.domain())).append(',').append(row.protectedPermission());
                for (String role : matrix.roles()) {
                    MatrixCell cell = row.cellsByRole().get(role);
                    sb.append(',').append(cell != null ? cell.state().name() : "UNASSIGNED");
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    private String csv(String value) {
        String safe = value == null ? "" : value;
        if (!safe.isEmpty() && "=+-@".indexOf(safe.charAt(0)) >= 0) safe = "'" + safe;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private MatrixCell resolveMatrixCell(
            String roleId,
            PermissionCatalogItem perm,
            Map<String, IamM52RolePermissionMappingEntity> directMap,
            Map<String, List<String>> parentMap
    ) {
        if (perm.protectedPermission()) {
            return new MatrixCell(roleId, perm.permissionKey(), MatrixCellState.PROTECTED_BLOCKED, false, false, true, false, null, null, "Protected permission restricted");
        }

        // Deny anywhere in the inheritance chain takes precedence over all allows.
        IamM52RolePermissionMappingEntity direct = directMap.get(key(roleId, perm.permissionKey()));
        if (direct != null && "EXPLICIT_DENY".equalsIgnoreCase(direct.getMappingEffect())) {
            return new MatrixCell(roleId, perm.permissionKey(), MatrixCellState.EXPLICIT_DENY, true, false, false, false, null, direct.getConditionalExpression(), "Explicit deny overrides allow");
        }
        Set<String> ancestors = hierarchyService.collectAncestors(roleId, parentMap);
        for (String ancestor : ancestors) {
            IamM52RolePermissionMappingEntity inherited = directMap.get(key(ancestor, perm.permissionKey()));
            if (inherited != null && "EXPLICIT_DENY".equalsIgnoreCase(inherited.getMappingEffect())) {
                return new MatrixCell(roleId, perm.permissionKey(), MatrixCellState.EXPLICIT_DENY, false, false, false, false, ancestor, inherited.getConditionalExpression(), "Inherited explicit deny from " + ancestor);
            }
        }
        if (direct != null) {
            if (direct.getConditionalExpression() != null && !direct.getConditionalExpression().isBlank()) {
                return new MatrixCell(roleId, perm.permissionKey(), MatrixCellState.CONDITIONAL, true, false, false, true, null, direct.getConditionalExpression(), "Conditional configured mapping (not effective)");
            }
            return new MatrixCell(roleId, perm.permissionKey(), MatrixCellState.DIRECT_ALLOW, true, false, false, false, null, null, "Direct configured mapping (effective blocked by NO-GO)");
        }

        // Check inherited allows only after every possible deny.
        String allowParent = null;
        for (String ancestor : ancestors) {
            IamM52RolePermissionMappingEntity ancMap = directMap.get(key(ancestor, perm.permissionKey()));
            if (ancMap != null) {
                if (allowParent == null) {
                    allowParent = ancestor;
                }
            }
        }
        if (allowParent != null) {
            return new MatrixCell(roleId, perm.permissionKey(), MatrixCellState.INHERITED_ALLOW, false, false, false, false, allowParent, null, "Inherited from " + allowParent + " (effective blocked by NO-GO)");
        }

        return new MatrixCell(roleId, perm.permissionKey(), MatrixCellState.UNASSIGNED, false, false, false, false, null, null, "Not assigned");
    }

    private Map<String, IamM52RolePermissionMappingEntity> loadMappingsIndex(Long tenantId) {
        Map<String, IamM52RolePermissionMappingEntity> index = new HashMap<>();
        for (IamM52RolePermissionMappingEntity m : mappingRepository.findByTenantIdIsNull()) {
            index.put(key(m.getCanonicalRoleId(), m.getPermissionKey()), m);
        }
        if (tenantId != null) {
            for (IamM52RolePermissionMappingEntity m : mappingRepository.findByTenantId(tenantId)) {
                String mappingKey = key(m.getCanonicalRoleId(), m.getPermissionKey());
                IamM52RolePermissionMappingEntity platform = index.get(mappingKey);
                if (platform == null || !"EXPLICIT_DENY".equalsIgnoreCase(platform.getMappingEffect())) {
                    index.put(mappingKey, m);
                }
            }
        }
        return index;
    }

    private List<String> resolveMatrixRoles(List<String> roleFilter) {
        if (roleFilter != null && !roleFilter.isEmpty()) {
            return roleFilter.stream().filter(r -> r != null && !r.isBlank()).map(String::trim).limit(12).toList();
        }
        return roleRegistryService.definitions().stream()
                .map(RoleRegistryDtos.RoleDefinition::canonicalId)
                .limit(8)
                .toList();
    }

    private String key(String roleId, String permissionKey) {
        return roleId.toUpperCase(Locale.ROOT) + "|" + permissionKey.toLowerCase(Locale.ROOT);
    }

    private String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception ex) {
            return "[]";
        }
    }
}
