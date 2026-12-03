package com.hyrrapp.common.iam.matrix;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.rolepermission.RolePermissionGovernanceService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static com.hyrrapp.common.iam.matrix.IamMatrixModels.*;

@Service
@RequiredArgsConstructor
public class IamPermissionCatalogService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final PermissionRegistryService permissionRegistryService;
    private final RolePermissionGovernanceService rolePermissionGovernanceService;
    private final IamAdminSecurityService securityService;
    private final IamM52PermissionMetadataRepository metadataRepository;
    private final IamM52RolePermissionMappingRepository mappingRepository;
    private final IamM52MappingChangeRequestRepository changeRequestRepository;
    private final IamM52AuditHistoryRepository auditHistoryRepository;
    private final EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public CatalogSummary getCatalogSummary(Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        List<PermissionCatalogItem> all = buildCatalogItems();

        Map<String, Long> byDomain = all.stream()
                .collect(Collectors.groupingBy(PermissionCatalogItem::domain, TreeMap::new, Collectors.counting()));
        Map<String, Long> byLifecycle = all.stream()
                .collect(Collectors.groupingBy(PermissionCatalogItem::lifecycleStatus, TreeMap::new, Collectors.counting()));

        long protectedCount = all.stream().filter(PermissionCatalogItem::protectedPermission).count();
        long nonDelegableCount = all.stream().filter(PermissionCatalogItem::nonDelegable).count();
        long conditionalCount = all.stream().filter(PermissionCatalogItem::conditional).count();
        long bundleCount = safeCount("SELECT COUNT(*) FROM iam_m52_permission_bundles");

        return new CatalogSummary(
                all.size(),
                protectedCount,
                nonDelegableCount,
                conditionalCount,
                bundleCount,
                byDomain,
                byLifecycle,
                rolePermissionGovernanceService.overview().status().name()
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<PermissionCatalogItem> listPermissions(
            Long tenantId,
            String search,
            String domain,
            String namespace,
            String resource,
            String action,
            String sensitivity,
            String lifecycleStatus,
            Boolean protectedOnly,
            Boolean nonDelegableOnly,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        String needle = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<PermissionCatalogItem> filtered = buildCatalogItems().stream()
                .filter(p -> needle.isEmpty()
                        || p.permissionKey().toLowerCase(Locale.ROOT).contains(needle)
                        || p.domain().toLowerCase(Locale.ROOT).contains(needle)
                        || p.resource().toLowerCase(Locale.ROOT).contains(needle)
                        || p.description().toLowerCase(Locale.ROOT).contains(needle))
                .filter(p -> domain == null || domain.isBlank() || p.domain().equalsIgnoreCase(domain.trim()))
                .filter(p -> namespace == null || namespace.isBlank() || p.namespace().equalsIgnoreCase(namespace.trim()))
                .filter(p -> resource == null || resource.isBlank() || p.resource().equalsIgnoreCase(resource.trim()))
                .filter(p -> action == null || action.isBlank() || p.action().equalsIgnoreCase(action.trim()))
                .filter(p -> sensitivity == null || sensitivity.isBlank() || p.sensitivity().equalsIgnoreCase(sensitivity.trim()))
                .filter(p -> lifecycleStatus == null || lifecycleStatus.isBlank() || p.lifecycleStatus().equalsIgnoreCase(lifecycleStatus.trim()))
                .filter(p -> protectedOnly == null || !protectedOnly || p.protectedPermission())
                .filter(p -> nonDelegableOnly == null || !nonDelegableOnly || p.nonDelegable())
                .toList();

        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());
        int totalPages = (int) Math.ceil((double) filtered.size() / safeSize);

        return PageResponse.<PermissionCatalogItem>builder()
                .content(filtered.subList(from, to))
                .page(safePage)
                .size(safeSize)
                .totalElements(filtered.size())
                .totalPages(totalPages)
                .first(safePage == 0)
                .last(safePage + 1 >= totalPages)
                .build();
    }

    @Transactional(readOnly = true)
    public PermissionCatalogDetail getPermissionDetail(String permissionKey, Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        PermissionCatalogItem item = buildCatalogItems().stream()
                .filter(p -> p.permissionKey().equalsIgnoreCase(permissionKey))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Permission not found: " + permissionKey));

        Optional<IamM52PermissionMetadataEntity> metaOpt = metadataRepository.findByPermissionKey(item.permissionKey());
        List<String> deps = metaOpt.map(m -> parseJsonList(m.getDependencyKeys())).orElse(List.of());
        List<String> conflicts = metaOpt.map(m -> parseJsonList(m.getConflictKeys())).orElse(List.of());

        List<String> roles = mappingRepository.findAll().stream()
                .filter(m -> m.getPermissionKey().equalsIgnoreCase(item.permissionKey()))
                .filter(m -> tenantId == null || tenantId.equals(m.getTenantId()) || m.getTenantId() == null)
                .map(IamM52RolePermissionMappingEntity::getCanonicalRoleId)
                .distinct()
                .sorted()
                .toList();

        List<PermissionBundleSummary> bundles = loadBundlesForPermission(item.permissionKey());
        List<AuditEventSummary> audit = auditHistoryRepository
                .findTop20ByTargetIdOrderByOccurredAtDescIdDesc(item.permissionKey())
                .stream()
                .map(this::toAuditSummary)
                .toList();

        return new PermissionCatalogDetail(item, deps, conflicts, roles, bundles, audit);
    }

    @Transactional(readOnly = true)
    public List<PermissionBundleSummary> listBundles(Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        try {
            List<Map<String, Object>> rows = tenantId == null
                    ? jdbcTemplate.queryForList("SELECT * FROM iam_m52_permission_bundles ORDER BY id ASC")
                    : jdbcTemplate.queryForList("SELECT * FROM iam_m52_permission_bundles WHERE tenant_id IS NULL OR tenant_id = ? ORDER BY id ASC", tenantId);
            List<PermissionBundleSummary> result = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                long bundleId = ((Number) row.get("id")).longValue();
                List<String> keys = jdbcTemplate.queryForList(
                        "SELECT permission_key FROM iam_m52_permission_bundle_items WHERE bundle_id = ? ORDER BY permission_key",
                        String.class,
                        bundleId
                );
                result.add(new PermissionBundleSummary(
                        bundleId,
                        String.valueOf(row.get("bundle_code")),
                        String.valueOf(row.get("bundle_type")),
                        String.valueOf(row.get("name")),
                        String.valueOf(row.get("domain")),
                        String.valueOf(row.get("status")),
                        String.valueOf(row.get("description")),
                        keys
                ));
            }
            return result;
        } catch (Exception ex) {
            return List.of();
        }
    }

    @Transactional
    public MatrixChangeRequestResponse submitMetadataChangeRequest(
            PermissionMetadataChangeRequest request,
            UserPrincipal actor
    ) {
        securityService.revalidateForMutation(request.tenantId(), actor);
        PermissionCatalogItem existing = buildCatalogItems().stream()
                .filter(p -> p.permissionKey().equalsIgnoreCase(request.permissionKey()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Unknown permission key: " + request.permissionKey()));

        if (existing.protectedPermission()) {
            throw new AccessDeniedException("Protected permission metadata cannot be modified through governance UI");
        }

        String payload = toJson(request);
        IamM52MappingChangeRequestEntity saved = changeRequestRepository.save(
                IamM52MappingChangeRequestEntity.builder()
                        .requestCode("IAM-M52-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .requestKind(ChangeRequestKind.PERMISSION_METADATA)
                        .tenantId(request.tenantId())
                        .scopeType(request.tenantId() == null ? "PLATFORM" : "COMPANY")
                        .targetIdentifier(existing.permissionKey())
                        .payloadJson(payload)
                        .impactSummary("Permission metadata lifecycle update (" + existing.lifecycleStatus() + " -> " + request.lifecycleStatus() + ")")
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

        recordAudit(actor, request.tenantId(), "PERMISSION_METADATA_REQUESTED", "PERMISSION", existing.permissionKey(), "SUCCESS", request.justification(), request.correlationId());
        return toRequestResponse(saved);
    }

    public boolean isProtectedPermissionKey(String permissionKey) {
        if (permissionKey == null) {
            return false;
        }
        return buildCatalogItems().stream()
                .anyMatch(p -> p.permissionKey().equalsIgnoreCase(permissionKey) && p.protectedPermission());
    }

    public List<PermissionCatalogItem> buildCatalogItems() {
        Map<String, IamM52PermissionMetadataEntity> metaMap = new HashMap<>();
        try {
            for (IamM52PermissionMetadataEntity m : metadataRepository.findAll()) {
                metaMap.put(m.getPermissionKey().toLowerCase(Locale.ROOT), m);
            }
        } catch (Exception ignored) {
            // Slice tests may mock empty repo
        }

        List<PermissionCatalogItem> items = new ArrayList<>();
        for (PermissionRegistryModels.PermissionDefinition def : permissionRegistryService.definitions()) {
            IamM52PermissionMetadataEntity meta = metaMap.get(def.key().toLowerCase(Locale.ROOT));
            boolean isProtected = def.sensitivity() == PermissionRegistryModels.Sensitivity.PROTECTED
                    || def.key().startsWith("iam.boundary.")
                    || (meta != null && meta.isProtectedPermission());
            boolean nonDelegable = isProtected || meta == null || meta.isNonDelegable();
            String condRule = meta != null ? meta.getConditionalRule() : null;
            String lifecycle = meta != null ? meta.getLifecycleStatus() : def.status().name();
            String desc = meta != null && !meta.getDescription().isBlank()
                    ? meta.getDescription()
                    : def.owningDomain() + " " + def.resource() + " " + def.action();

            long assignedRoles = 0L;
            try {
                assignedRoles = mappingRepository.countByPermissionKey(def.key());
            } catch (Exception ignored) {
                assignedRoles = 0L;
            }

            items.add(new PermissionCatalogItem(
                    def.canonicalId(),
                    def.key(),
                    def.namespace(),
                    def.resource(),
                    def.action(),
                    def.owningDomain(),
                    def.sensitivity().name(),
                    lifecycle,
                    isProtected,
                    nonDelegable,
                    condRule != null && !condRule.isBlank(),
                    condRule,
                    desc,
                    def.provenance(),
                    assignedRoles,
                    0L,
                    meta != null ? meta.getVersion() : 0L
            ));
        }
        return items;
    }

    public void recordAudit(
            UserPrincipal actor,
            Long tenantId,
            String actionType,
            String targetType,
            String targetId,
            String outcome,
            String reason,
            String correlationId
    ) {
        String eventCode = "IAM-M52-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String roleName = actor.getRole() != null ? actor.getRole().name() : "UNKNOWN";
        auditHistoryRepository.save(IamM52AuditHistoryEntity.builder()
                .eventCode(eventCode)
                .tenantId(tenantId)
                .actorId(actor.getId())
                .actorRole(roleName)
                .actionType(actionType)
                .targetType(targetType)
                .targetId(targetId)
                .outcome(outcome)
                .reason(reason)
                .correlationId(correlationId)
                .metadataJson("{\"eventCode\":\"" + eventCode + "\"}")
                .occurredAt(Instant.now())
                .build());

        try {
            enterpriseAuditIntegrityService.recordEvent(
                    RecordAuditEventRequest.builder()
                            .eventType("IAM_MATRIX_" + actionType)
                            .eventCategory("SECURITY")
                            .actorType("USER")
                            .actorId(actor.getId().toString())
                            .companyId(tenantId)
                            .targetResourceType(targetType)
                            .targetResourceId(targetId)
                            .action(actionType)
                            .outcome(outcome)
                            .reason(reason)
                            .correlationId(correlationId)
                            .sourceComponent("IAM_MATRIX_M52")
                            .metadata(Map.of("eventCode", eventCode))
                            .eventTimestamp(Instant.now())
                            .build(),
                    actor.getUsername(),
                    roleName
            );
        } catch (Exception ignored) {
            // Append-only M52 audit record already persisted
        }
    }

    public MatrixChangeRequestResponse toRequestResponse(IamM52MappingChangeRequestEntity e) {
        return new MatrixChangeRequestResponse(
                e.getId(),
                e.getRequestCode(),
                e.getRequestKind(),
                e.getTenantId(),
                e.getScopeType(),
                e.getTargetIdentifier(),
                e.getImpactSummary(),
                e.getJustification(),
                e.getRequestedState(),
                e.getApprovedState(),
                e.getPublishedState(),
                e.getEffectiveState(),
                e.getStatus(),
                e.getRequesterId(),
                e.getApproverId(),
                e.getExecutorId(),
                e.getDecisionReason(),
                e.getExecutionBlockerReason(),
                e.getCorrelationId(),
                e.getRequestedAt(),
                e.getApprovedAt(),
                e.getPublishedAt(),
                e.getVersion()
        );
    }

    public AuditEventSummary toAuditSummary(IamM52AuditHistoryEntity e) {
        return new AuditEventSummary(
                e.getEventCode(),
                securityService.maskActorId(e.getActorId()),
                e.getActorRole(),
                e.getActionType(),
                e.getTargetType(),
                e.getTargetId(),
                e.getOutcome(),
                e.getReason(),
                e.getOccurredAt()
        );
    }

    private List<PermissionBundleSummary> loadBundlesForPermission(String permissionKey) {
        try {
            List<Long> bundleIds = jdbcTemplate.queryForList(
                    "SELECT bundle_id FROM iam_m52_permission_bundle_items WHERE permission_key = ?",
                    Long.class,
                    permissionKey
            );
            if (bundleIds.isEmpty()) {
                return List.of();
            }
            return listBundles(null, null).stream()
                    .filter(b -> bundleIds.contains(b.id()))
                    .toList();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private long safeCount(String sql) {
        try {
            Long val = jdbcTemplate.queryForObject(sql, Long.class);
            return val != null ? val : 0L;
        } catch (Exception ex) {
            return 0L;
        }
    }

    private List<String> parseJsonList(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        try {
            return MAPPER.readValue(raw, new TypeReference<>() {});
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
