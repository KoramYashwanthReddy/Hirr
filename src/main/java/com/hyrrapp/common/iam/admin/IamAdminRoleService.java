package com.hyrrapp.common.iam.admin;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.*;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

import static com.hyrrapp.common.iam.admin.IamAdminModels.*;

@Service
@RequiredArgsConstructor
public class IamAdminRoleService {

    private static final Set<String> VALID_CLASSIFICATIONS = Set.of(
            "PLATFORM", "SYSTEM", "COMPANY", "RECRUITMENT", "SUPPORT", "BILLING", "SECURITY", "SPECIALIST", "GENERAL"
    );
    private static final Set<String> VALID_LIFECYCLES = Set.of(
            "DRAFT", "REVIEWED", "ACTIVE", "SUSPENDED", "DEPRECATED", "RETIRED", "ARCHIVED"
    );

    private final JdbcTemplate jdbcTemplate;
    private final IamAdminSecurityService securityService;
    private final IamAdminRoleChangeRequestRepository changeRequestRepository;
    private final IamAdminActivityHistoryRepository activityHistoryRepository;
    private final RoleRegistryService roleRegistryService;
    private final RoleRegistryGovernanceService roleRegistryGovernanceService;
    private final RoleRegistryCommandService roleRegistryCommandService;
    private final PermissionRegistryService permissionRegistryService;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<SystemRoleSummary> listRoles(
            Long tenantId,
            String search,
            String scopeType,
            String classification,
            String lifecycle,
            Boolean protectedOnly,
            String sortBy,
            String sortDir,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        List<SystemRoleSummary> combined = new ArrayList<>();
        combined.addAll(loadPersistedRoles(tenantId));
        if (tenantId == null) {
            combined.addAll(loadDiscoveredEnumRoles(combined));
        }

        String needle = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<SystemRoleSummary> filtered = combined.stream()
                .filter(r -> needle.isEmpty()
                        || r.canonicalId().toLowerCase(Locale.ROOT).contains(needle)
                        || r.roleCode().toLowerCase(Locale.ROOT).contains(needle)
                        || r.classification().toLowerCase(Locale.ROOT).contains(needle)
                        || r.description().toLowerCase(Locale.ROOT).contains(needle))
                .filter(r -> scopeType == null || scopeType.isBlank() || r.scopeType().equalsIgnoreCase(scopeType.trim()))
                .filter(r -> classification == null || classification.isBlank() || r.classification().equalsIgnoreCase(classification.trim()))
                .filter(r -> lifecycle == null || lifecycle.isBlank() || r.lifecycle().equalsIgnoreCase(lifecycle.trim()))
                .filter(r -> protectedOnly == null || !protectedOnly || r.protectedRole() || r.reservedSystemRole())
                .sorted(buildComparator(sortBy, sortDir))
                .toList();

        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());
        List<SystemRoleSummary> slice = filtered.subList(from, to);
        int totalPages = (int) Math.ceil((double) filtered.size() / safeSize);

        return PageResponse.<SystemRoleSummary>builder()
                .content(slice)
                .page(safePage)
                .size(safeSize)
                .totalElements(filtered.size())
                .totalPages(totalPages)
                .first(safePage == 0)
                .last(safePage + 1 >= totalPages)
                .build();
    }

    @Transactional(readOnly = true)
    public SystemRoleDetailResponse getRoleDetail(long roleId, Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        SystemRoleSummary summary = loadSinglePersistedRole(roleId, tenantId);
        RoleAssignmentStats stats = computeAssignmentStats(summary);
        RoleDependencyAnalysis dependencies = computeDependencies(summary);
        List<RolePermissionEntry> permissions = resolveRolePermissions(summary);
        RoleImpactAssessment impact = assessImpact(summary, "INSPECT", stats, dependencies);
        List<RoleVersionEntry> versions = loadRoleVersions(roleId);
        List<RoleChangeRequestResponse> requests = changeRequestRepository
                .findTop20ByTargetRoleIdOrderByRequestedAtDescIdDesc(roleId)
                .stream()
                .map(this::toResponse)
                .toList();
        List<ActivityItem> timeline = activityHistoryRepository
                .findTop20ByTargetTypeAndTargetIdOrderByOccurredAtDescIdDesc("CANONICAL_ROLE", summary.canonicalId())
                .stream()
                .map(this::toActivityItem)
                .toList();

        return new SystemRoleDetailResponse(
                summary,
                stats,
                dependencies,
                permissions,
                impact,
                versions,
                requests,
                timeline
        );
    }

    @Transactional(readOnly = true)
    public RoleImpactAssessment previewImpact(long roleId, Long tenantId, String operation, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        SystemRoleSummary summary = loadSinglePersistedRole(roleId, tenantId);
        RoleAssignmentStats stats = computeAssignmentStats(summary);
        RoleDependencyAnalysis deps = computeDependencies(summary);
        return assessImpact(summary, operation == null ? "UPDATE" : operation, stats, deps);
    }

    @Transactional(readOnly = true)
    public RoleVersionComparison compareVersions(long roleId, long baseRevision, long targetRevision, Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        SystemRoleSummary summary = loadSinglePersistedRole(roleId, tenantId);
        List<RoleVersionEntry> versions = loadRoleVersions(roleId);

        RoleVersionEntry base = versions.stream().filter(v -> v.revision() == baseRevision).findFirst()
                .orElseThrow(() -> new BadRequestException("Base revision not found: " + baseRevision));
        RoleVersionEntry target = versions.stream().filter(v -> v.revision() == targetRevision).findFirst()
                .orElseThrow(() -> new BadRequestException("Target revision not found: " + targetRevision));

        List<FieldDiff> diffs = List.of(
                new FieldDiff("revision", String.valueOf(base.revision()), String.valueOf(target.revision())),
                new FieldDiff("reason", base.reason(), target.reason()),
                new FieldDiff("snapshot", base.snapshotJson(), target.snapshotJson())
        );

        return new RoleVersionComparison(
                roleId,
                summary.canonicalId(),
                baseRevision,
                targetRevision,
                base.snapshotJson(),
                target.snapshotJson(),
                diffs
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<AssignedIdentitySummary> listAssignedIdentities(
            long roleId,
            Long tenantId,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        SystemRoleSummary summary = loadSinglePersistedRole(roleId, tenantId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(50, Math.max(1, size));

        List<AssignedIdentitySummary> items = new ArrayList<>();
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    """
                    SELECT a.principal_id, a.status, a.scope_type, a.effective_at,
                           u.email, u.first_name, u.last_name, u.role, u.active, u.deleted
                    FROM iam_role_assignments a
                    JOIN users u ON u.id = a.principal_id
                    WHERE a.canonical_role = ?
                      AND (? IS NULL OR a.tenant_id = ?)
                    ORDER BY a.effective_at DESC, a.id DESC
                    """,
                    summary.canonicalId(),
                    tenantId,
                    tenantId
            );
            for (Map<String, Object> row : rows) {
                long uid = ((Number) row.get("principal_id")).longValue();
                String email = (String) row.get("email");
                String first = (String) row.get("first_name");
                String last = (String) row.get("last_name");
                String label = ((first != null ? first : "") + " " + (last != null ? last : "")).trim();
                if (label.isEmpty()) {
                    label = securityService.maskActorId(uid);
                }
                items.add(new AssignedIdentitySummary(
                        uid,
                        securityService.maskEmail(email),
                        label,
                        String.valueOf(row.get("role")),
                        Boolean.TRUE.equals(row.get("active")) && !Boolean.TRUE.equals(row.get("deleted")),
                        String.valueOf(row.get("status")),
                        String.valueOf(row.get("scope_type")),
                        toInstant(row.get("effective_at"))
                ));
            }
        } catch (Exception ignored) {
            // Fall through to enum-backed fallback if assignment table query is unavailable in slice context
        }

        if (items.isEmpty() && "CORE_SYSTEM".equalsIgnoreCase(summary.namespace())) {
            try {
                Role enumRole = Role.valueOf(summary.roleCode());
                List<User> users = userRepository.findAllByRole(enumRole);
                for (User u : users) {
                    items.add(new AssignedIdentitySummary(
                            u.getId(),
                            securityService.maskEmail(u.getEmail()),
                            u.getName() != null ? u.getName() : securityService.maskActorId(u.getId()),
                            u.getRole().name(),
                            u.isActive() && !u.isDeleted(),
                            "ENUM_PRIMARY_ROLE",
                            "PLATFORM",
                            null
                    ));
                }
            } catch (IllegalArgumentException ignored) {
                // Not a core enum role
            }
        }

        int from = Math.min(safePage * safeSize, items.size());
        int to = Math.min(from + safeSize, items.size());
        int totalPages = (int) Math.ceil((double) items.size() / safeSize);

        return PageResponse.<AssignedIdentitySummary>builder()
                .content(items.subList(from, to))
                .page(safePage)
                .size(safeSize)
                .totalElements(items.size())
                .totalPages(totalPages)
                .first(safePage == 0)
                .last(safePage + 1 >= totalPages)
                .build();
    }

    @Transactional(readOnly = true)
    public PageResponse<RoleChangeRequestResponse> listChangeRequests(
            Long tenantId,
            RoleChangeRequestStatus status,
            Long targetRoleId,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        var result = changeRequestRepository.findFiltered(
                tenantId,
                status,
                targetRoleId,
                org.springframework.data.domain.PageRequest.of(safePage, safeSize)
        );
        return PageResponse.<RoleChangeRequestResponse>builder()
                .content(result.getContent().stream().map(this::toResponse).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .first(result.isFirst())
                .last(result.isLast())
                .build();
    }

    @Transactional
    public RoleChangeRequestResponse submitCreateRequest(CreateRoleChangeRequest req, UserPrincipal actor) {
        securityService.revalidateForMutation(req.tenantId(), actor);
        validateNamespaceAndCode(req.namespace(), req.roleCode());
        if (!VALID_CLASSIFICATIONS.contains(req.classification())) {
            throw new BadRequestException("Unsupported role classification: " + req.classification());
        }
        if (securityService.isReservedRoleCode(req.roleCode()) || req.protectedRole()) {
            throw new AccessDeniedException("Protected or reserved system role creation is restricted");
        }

        String scopeType = req.tenantId() == null ? "PLATFORM" : "TENANT";
        IamAdminRoleChangeRequestEntity saved = changeRequestRepository.save(
                IamAdminRoleChangeRequestEntity.builder()
                        .requestCode(nextRequestCode())
                        .requestType(RoleChangeRequestType.CREATE_ROLE)
                        .tenantId(req.tenantId())
                        .scopeType(scopeType)
                        .namespace(req.namespace().trim().toUpperCase(Locale.ROOT))
                        .roleCode(req.roleCode().trim().toUpperCase(Locale.ROOT))
                        .classification(req.classification())
                        .owner(req.owner())
                        .provenance(req.provenance())
                        .description(req.description())
                        .protectedRole(false)
                        .targetLifecycle("DRAFT")
                        .justification(req.justification())
                        .impactSummary("New governed role draft request; does not grant effective permissions until approved and published.")
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .publishedState("NOT_PUBLISHED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(RoleChangeRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(req.correlationId())
                        .build()
        );

        securityService.recordActivity(
                actor,
                req.tenantId(),
                "ROLE_CREATE_REQUESTED",
                "CANONICAL_ROLE",
                saved.getNamespace() + ":" + saved.getRoleCode(),
                "SUCCESS",
                req.justification(),
                req.correlationId(),
                "{\"requestCode\":\"" + saved.getRequestCode() + "\"}"
        );
        return toResponse(saved);
    }

    @Transactional
    public RoleChangeRequestResponse submitCloneRequest(long sourceRoleId, CloneRoleChangeRequest req, UserPrincipal actor) {
        securityService.revalidateForMutation(req.tenantId(), actor);
        validateNamespaceAndCode(req.namespace(), req.roleCode());
        SystemRoleSummary source = loadSinglePersistedRole(sourceRoleId, req.tenantId());
        if (securityService.isReservedRoleCode(req.roleCode()) || req.protectedRole()) {
            throw new AccessDeniedException("Protected or reserved role cloning into protected target is restricted");
        }

        String classification = (req.classification() != null && !req.classification().isBlank())
                ? req.classification()
                : source.classification();
        if (!VALID_CLASSIFICATIONS.contains(classification)) {
            throw new BadRequestException("Unsupported role classification: " + classification);
        }

        String owner = (req.owner() != null && !req.owner().isBlank()) ? req.owner() : source.owner();
        String description = (req.description() != null && !req.description().isBlank())
                ? req.description()
                : "Cloned from " + source.canonicalId() + ": " + source.description();

        IamAdminRoleChangeRequestEntity saved = changeRequestRepository.save(
                IamAdminRoleChangeRequestEntity.builder()
                        .requestCode(nextRequestCode())
                        .requestType(RoleChangeRequestType.CLONE_ROLE)
                        .sourceRoleId(sourceRoleId)
                        .tenantId(req.tenantId())
                        .scopeType(req.tenantId() == null ? "PLATFORM" : "TENANT")
                        .namespace(req.namespace().trim().toUpperCase(Locale.ROOT))
                        .roleCode(req.roleCode().trim().toUpperCase(Locale.ROOT))
                        .classification(classification)
                        .owner(owner)
                        .provenance(req.provenance())
                        .description(description)
                        .protectedRole(false)
                        .targetLifecycle("DRAFT")
                        .justification(req.justification())
                        .impactSummary("Clone from " + source.canonicalId() + " (rev " + source.version() + "); no effective permissions granted.")
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .publishedState("NOT_PUBLISHED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(RoleChangeRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(req.correlationId())
                        .build()
        );

        securityService.recordActivity(
                actor,
                req.tenantId(),
                "ROLE_CLONE_REQUESTED",
                "CANONICAL_ROLE",
                saved.getNamespace() + ":" + saved.getRoleCode(),
                "SUCCESS",
                req.justification(),
                req.correlationId(),
                "{\"sourceRoleId\":" + sourceRoleId + ",\"requestCode\":\"" + saved.getRequestCode() + "\"}"
        );
        return toResponse(saved);
    }

    @Transactional
    public RoleChangeRequestResponse submitMetadataUpdateRequest(
            long roleId,
            UpdateRoleMetadataChangeRequest req,
            UserPrincipal actor
    ) {
        SystemRoleSummary role = loadSinglePersistedRole(roleId, null);
        securityService.revalidateForMutation(role.tenantId(), actor);
        rejectProtectedRoleMutation(role);
        if (role.version() != req.expectedRoleVersion()) {
            throw new BadRequestException("Stale role version: expected " + req.expectedRoleVersion() + " but found " + role.version());
        }

        IamAdminRoleChangeRequestEntity saved = changeRequestRepository.save(
                IamAdminRoleChangeRequestEntity.builder()
                        .requestCode(nextRequestCode())
                        .requestType(RoleChangeRequestType.UPDATE_METADATA)
                        .targetRoleId(roleId)
                        .tenantId(role.tenantId())
                        .scopeType(role.scopeType())
                        .namespace(role.namespace())
                        .roleCode(role.roleCode())
                        .classification(role.classification())
                        .owner(role.owner())
                        .provenance(req.provenance())
                        .description(req.description())
                        .protectedRole(role.protectedRole())
                        .targetLifecycle(role.lifecycle())
                        .justification(req.justification())
                        .impactSummary("Metadata update for " + role.canonicalId() + " (expected version " + req.expectedRoleVersion() + ").")
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .publishedState("NOT_PUBLISHED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(RoleChangeRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(req.correlationId())
                        .expectedRoleVersion(req.expectedRoleVersion())
                        .build()
        );

        securityService.recordActivity(
                actor,
                role.tenantId(),
                "ROLE_METADATA_REQUESTED",
                "CANONICAL_ROLE",
                role.canonicalId(),
                "SUCCESS",
                req.justification(),
                req.correlationId(),
                "{\"requestCode\":\"" + saved.getRequestCode() + "\"}"
        );
        return toResponse(saved);
    }

    @Transactional
    public RoleChangeRequestResponse submitLifecycleRequest(
            long roleId,
            LifecycleRoleChangeRequest req,
            UserPrincipal actor
    ) {
        SystemRoleSummary role = loadSinglePersistedRole(roleId, null);
        securityService.revalidateForMutation(role.tenantId(), actor);
        rejectProtectedRoleMutation(role);
        if (!VALID_LIFECYCLES.contains(req.targetLifecycle())) {
            throw new BadRequestException("Unsupported target lifecycle: " + req.targetLifecycle());
        }
        if (role.version() != req.expectedRoleVersion()) {
            throw new BadRequestException("Stale role version: expected " + req.expectedRoleVersion() + " but found " + role.version());
        }

        IamAdminRoleChangeRequestEntity saved = changeRequestRepository.save(
                IamAdminRoleChangeRequestEntity.builder()
                        .requestCode(nextRequestCode())
                        .requestType(RoleChangeRequestType.TRANSITION_LIFECYCLE)
                        .targetRoleId(roleId)
                        .tenantId(role.tenantId())
                        .scopeType(role.scopeType())
                        .namespace(role.namespace())
                        .roleCode(role.roleCode())
                        .classification(role.classification())
                        .owner(role.owner())
                        .provenance(role.provenance())
                        .description(role.description())
                        .protectedRole(role.protectedRole())
                        .targetLifecycle(req.targetLifecycle())
                        .justification(req.justification())
                        .impactSummary("Lifecycle transition " + role.lifecycle() + " -> " + req.targetLifecycle() + " for " + role.canonicalId())
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .publishedState("NOT_PUBLISHED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(RoleChangeRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(req.correlationId())
                        .expectedRoleVersion(req.expectedRoleVersion())
                        .build()
        );

        securityService.recordActivity(
                actor,
                role.tenantId(),
                "ROLE_LIFECYCLE_REQUESTED",
                "CANONICAL_ROLE",
                role.canonicalId(),
                "SUCCESS",
                req.justification(),
                req.correlationId(),
                "{\"targetLifecycle\":\"" + req.targetLifecycle() + "\"}"
        );
        return toResponse(saved);
    }

    @Transactional
    public RoleChangeRequestResponse decideRequest(long requestId, DecisionRequest req, UserPrincipal actor) {
        IamAdminRoleChangeRequestEntity entity = changeRequestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Role change request not found: " + requestId));
        securityService.revalidateForMutation(entity.getTenantId(), actor);

        if (entity.getVersion() != req.expectedVersion()) {
            throw new BadRequestException("Stale governance request version");
        }
        if (entity.getStatus() != RoleChangeRequestStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Governance request is no longer pending approval");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId())) {
            throw new AccessDeniedException("Self-approval of role governance request is prohibited");
        }

        entity.setApproverId(actor.getId());
        entity.setDecisionReason(req.reason());
        entity.setApprovedAt(Instant.now());
        if (req.approve()) {
            entity.setApprovedState("APPROVED");
            entity.setStatus(RoleChangeRequestStatus.APPROVED);
        } else {
            entity.setApprovedState("REJECTED");
            entity.setStatus(RoleChangeRequestStatus.REJECTED);
        }
        IamAdminRoleChangeRequestEntity saved = changeRequestRepository.save(entity);

        securityService.recordActivity(
                actor,
                entity.getTenantId(),
                req.approve() ? "ROLE_REQUEST_APPROVED" : "ROLE_REQUEST_REJECTED",
                "ROLE_CHANGE_REQUEST",
                entity.getRequestCode(),
                "SUCCESS",
                req.reason(),
                req.correlationId(),
                "{}"
        );
        return toResponse(saved);
    }

    @Transactional
    public RoleChangeRequestResponse publishRequest(long requestId, PublishRequest req, UserPrincipal actor) {
        IamAdminRoleChangeRequestEntity entity = changeRequestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Role change request not found: " + requestId));
        securityService.revalidateForMutation(entity.getTenantId(), actor);

        if (entity.getVersion() != req.expectedVersion()) {
            throw new BadRequestException("Stale governance request version");
        }
        if (entity.getStatus() != RoleChangeRequestStatus.APPROVED) {
            throw new BadRequestException("Request must be independently approved before publishing");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId()) || Objects.equals(entity.getApproverId(), actor.getId())) {
            throw new AccessDeniedException("Publishing requires an independent operator distinct from requester and approver");
        }

        // Delegate to canonical RoleRegistryGovernanceService / RoleRegistryCommandService so
        // RoleRegistryMutationAuthority and NO-GO / protected-role controls remain authoritative and fail-closed.
        try {
            if (entity.getRequestType() == RoleChangeRequestType.CREATE_ROLE || entity.getRequestType() == RoleChangeRequestType.CLONE_ROLE) {
                var created = roleRegistryGovernanceService.createDraft(
                        new RoleRegistryGovernanceService.CreateDraft(
                                entity.getNamespace(),
                                entity.getRoleCode(),
                                entity.getTenantId(),
                                entity.getClassification(),
                                entity.getOwner(),
                                entity.getProvenance(),
                                entity.getDescription(),
                                entity.isProtectedRole(),
                                req.reason(),
                                req.correlationId()
                        ),
                        actor
                );
                entity.setTargetRoleId(created.id());
            } else if (entity.getRequestType() == RoleChangeRequestType.UPDATE_METADATA) {
                roleRegistryCommandService.updateMetadata(
                        entity.getTargetRoleId(),
                        entity.getExpectedRoleVersion(),
                        new RoleRegistryCommandService.Metadata(
                                entity.getDescription(),
                                entity.getProvenance(),
                                req.reason(),
                                req.correlationId()
                        ),
                        actor
                );
            } else if (entity.getRequestType() == RoleChangeRequestType.TRANSITION_LIFECYCLE) {
                roleRegistryCommandService.transition(
                        entity.getTargetRoleId(),
                        entity.getExpectedRoleVersion(),
                        entity.getTargetLifecycle(),
                        req.reason(),
                        req.correlationId(),
                        actor
                );
            }

            entity.setExecutorId(actor.getId());
            entity.setPublishedState("PUBLISHED");
            entity.setEffectiveState("NOT_EFFECTIVE");
            entity.setStatus(RoleChangeRequestStatus.PUBLISHED);
            entity.setPublishedAt(Instant.now());
            IamAdminRoleChangeRequestEntity saved = changeRequestRepository.save(entity);

            securityService.recordActivity(
                    actor,
                    entity.getTenantId(),
                    "ROLE_REQUEST_PUBLISHED",
                    "ROLE_CHANGE_REQUEST",
                    entity.getRequestCode(),
                    "SUCCESS",
                    req.reason(),
                    req.correlationId(),
                    "{}"
            );
            return toResponse(saved);
        } catch (AccessDeniedException ex) {
            entity.setPublishedState("BLOCKED");
            entity.setEffectiveState("NOT_EFFECTIVE");
            entity.setStatus(RoleChangeRequestStatus.EXECUTION_BLOCKED);
            entity.setExecutionBlockerReason(ex.getMessage());
            changeRequestRepository.save(entity);

            securityService.recordActivity(
                    actor,
                    entity.getTenantId(),
                    "ROLE_REQUEST_PUBLISH_BLOCKED",
                    "ROLE_CHANGE_REQUEST",
                    entity.getRequestCode(),
                    "BLOCKED",
                    ex.getMessage(),
                    req.correlationId(),
                    "{}"
            );
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivityItem> listActivityHistory(Long tenantId, String targetId, int page, int size, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        var result = activityHistoryRepository.findFiltered(
                tenantId,
                null,
                targetId == null || targetId.isBlank() ? null : targetId.trim(),
                org.springframework.data.domain.PageRequest.of(safePage, safeSize)
        );
        return PageResponse.<ActivityItem>builder()
                .content(result.getContent().stream().map(this::toActivityItem).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .first(result.isFirst())
                .last(result.isLast())
                .build();
    }

    private void rejectProtectedRoleMutation(SystemRoleSummary role) {
        if (role.protectedRole() || role.reservedSystemRole()) {
            throw new AccessDeniedException("Protected or reserved system role mutations are prohibited");
        }
    }

    private void validateNamespaceAndCode(String namespace, String roleCode) {
        if (namespace == null || !namespace.trim().toUpperCase(Locale.ROOT).matches("^[A-Z][A-Z0-9_]{0,59}$")
                || roleCode == null || !roleCode.trim().toUpperCase(Locale.ROOT).matches("^[A-Z][A-Z0-9_]{0,79}$")) {
            throw new BadRequestException("Invalid namespace or role code format");
        }
    }

    private List<SystemRoleSummary> loadPersistedRoles(Long tenantId) {
        List<Map<String, Object>> rows = tenantId == null
                ? jdbcTemplate.queryForList("SELECT * FROM iam_canonical_roles ORDER BY id ASC")
                : jdbcTemplate.queryForList("SELECT * FROM iam_canonical_roles WHERE tenant_id = ? ORDER BY id ASC", tenantId);

        List<SystemRoleSummary> list = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            long id = ((Number) row.get("id")).longValue();
            String canonicalId = String.valueOf(row.get("canonical_id"));
            String roleCode = String.valueOf(row.get("role_code"));
            String lifecycle = String.valueOf(row.get("lifecycle"));
            boolean protectedRole = Boolean.TRUE.equals(row.get("protected_role"));
            long activeCount = safeCount("SELECT COUNT(*) FROM iam_role_assignments WHERE canonical_role = ? AND status = 'ACTIVE'", canonicalId);
            long mappingCount = safeCount("SELECT COUNT(*) FROM iam_legacy_role_mappings WHERE role_id = ?", id);

            list.add(new SystemRoleSummary(
                    id,
                    canonicalId,
                    String.valueOf(row.get("namespace")),
                    roleCode,
                    row.get("tenant_id") != null ? ((Number) row.get("tenant_id")).longValue() : null,
                    String.valueOf(row.get("scope_type")),
                    String.valueOf(row.get("classification")),
                    String.valueOf(row.get("owner")),
                    String.valueOf(row.get("provenance")),
                    String.valueOf(row.get("description")),
                    protectedRole,
                    securityService.isReservedRoleCode(roleCode),
                    lifecycle,
                    "NONE",
                    "NONE",
                    "ACTIVE".equals(lifecycle) ? "PUBLISHED" : lifecycle,
                    "NO_GO_UNVERIFIED",
                    ((Number) row.get("version")).longValue(),
                    activeCount,
                    mappingCount,
                    "PERSISTED",
                    toInstant(row.get("created_at"))
            ));
        }
        return list;
    }

    private List<SystemRoleSummary> loadDiscoveredEnumRoles(List<SystemRoleSummary> persisted) {
        Set<String> existingCanonicalIds = new HashSet<>();
        for (SystemRoleSummary p : persisted) {
            existingCanonicalIds.add(p.canonicalId());
        }
        List<SystemRoleSummary> discovered = new ArrayList<>();
        for (RoleRegistryDtos.RoleDefinition def : roleRegistryService.definitions()) {
            if (existingCanonicalIds.contains(def.canonicalId())) {
                continue;
            }
            boolean reserved = securityService.isReservedRoleCode(def.code());
            discovered.add(new SystemRoleSummary(
                    null,
                    def.canonicalId(),
                    def.namespace(),
                    def.code(),
                    null,
                    def.scope(),
                    def.category(),
                    "PLATFORM_IDENTITY",
                    def.provenance(),
                    "Discovered " + def.namespace() + " role definition (" + def.status() + ")",
                    reserved || "CORE_SYSTEM".equals(def.namespace()),
                    reserved,
                    "DISCOVERED",
                    "NONE",
                    "NONE",
                    "DISCOVERED_ONLY",
                    "LEGACY_ENUM_ONLY",
                    0L,
                    0L,
                    0L,
                    "DISCOVERED",
                    null
            ));
        }
        return discovered;
    }

    private SystemRoleSummary loadSinglePersistedRole(long roleId, Long tenantId) {
        List<Map<String, Object>> rows = tenantId == null
                ? jdbcTemplate.queryForList("SELECT * FROM iam_canonical_roles WHERE id = ?", roleId)
                : jdbcTemplate.queryForList("SELECT * FROM iam_canonical_roles WHERE id = ? AND tenant_id = ?", roleId, tenantId);
        if (rows.isEmpty()) {
            throw new BadRequestException("Canonical role not found: " + roleId);
        }
        Map<String, Object> row = rows.getFirst();
        String canonicalId = String.valueOf(row.get("canonical_id"));
        String roleCode = String.valueOf(row.get("role_code"));
        String lifecycle = String.valueOf(row.get("lifecycle"));
        boolean protectedRole = Boolean.TRUE.equals(row.get("protected_role"));
        long activeCount = safeCount("SELECT COUNT(*) FROM iam_role_assignments WHERE canonical_role = ? AND status = 'ACTIVE'", canonicalId);
        long mappingCount = safeCount("SELECT COUNT(*) FROM iam_legacy_role_mappings WHERE role_id = ?", roleId);

        return new SystemRoleSummary(
                roleId,
                canonicalId,
                String.valueOf(row.get("namespace")),
                roleCode,
                row.get("tenant_id") != null ? ((Number) row.get("tenant_id")).longValue() : null,
                String.valueOf(row.get("scope_type")),
                String.valueOf(row.get("classification")),
                String.valueOf(row.get("owner")),
                String.valueOf(row.get("provenance")),
                String.valueOf(row.get("description")),
                protectedRole,
                securityService.isReservedRoleCode(roleCode),
                lifecycle,
                "NONE",
                "NONE",
                "ACTIVE".equals(lifecycle) ? "PUBLISHED" : lifecycle,
                "NO_GO_UNVERIFIED",
                ((Number) row.get("version")).longValue(),
                activeCount,
                mappingCount,
                "PERSISTED",
                toInstant(row.get("created_at"))
        );
    }

    private RoleAssignmentStats computeAssignmentStats(SystemRoleSummary role) {
        long active = safeCount("SELECT COUNT(*) FROM iam_role_assignments WHERE canonical_role = ? AND status = 'ACTIVE'", role.canonicalId());
        long pending = safeCount("SELECT COUNT(*) FROM iam_role_assignments WHERE canonical_role = ? AND status = 'PENDING'", role.canonicalId());
        long expired = safeCount("SELECT COUNT(*) FROM iam_role_assignments WHERE canonical_role = ? AND status = 'EXPIRED'", role.canonicalId());
        long revoked = safeCount("SELECT COUNT(*) FROM iam_role_assignments WHERE canonical_role = ? AND status = 'REVOKED'", role.canonicalId());
        long enumUsers = 0L;
        if ("CORE_SYSTEM".equalsIgnoreCase(role.namespace())) {
            try {
                enumUsers = userRepository.countByRole(Role.valueOf(role.roleCode()));
            } catch (IllegalArgumentException ignored) {
                enumUsers = 0L;
            }
        }
        return new RoleAssignmentStats(active, pending, expired, revoked, enumUsers);
    }

    private RoleDependencyAnalysis computeDependencies(SystemRoleSummary role) {
        List<String> parents = new ArrayList<>();
        List<String> children = new ArrayList<>();
        try {
            parents = jdbcTemplate.queryForList(
                    "SELECT inherited_role FROM role_hierarchy_relationships WHERE inheriting_role = ?",
                    String.class,
                    role.canonicalId()
            );
            children = jdbcTemplate.queryForList(
                    "SELECT inheriting_role FROM role_hierarchy_relationships WHERE inherited_role = ?",
                    String.class,
                    role.canonicalId()
            );
        } catch (Exception ignored) {
            // Hierarchy tables may be empty or unavailable in slice tests
        }

        List<String> sodRules = new ArrayList<>();
        try {
            sodRules = jdbcTemplate.queryForList(
                    "SELECT rule_code FROM iam_sod_rules WHERE active = TRUE AND (primary_subject = ? OR conflicting_subject = ?)",
                    String.class,
                    role.canonicalId(),
                    role.canonicalId()
            );
        } catch (Exception ignored) {
            // Ignore if SoD table unavailable
        }

        List<LegacyMappingSummary> mappings = new ArrayList<>();
        if (role.id() != null) {
            try {
                List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                        "SELECT id, source, legacy_code, verification_state, lifecycle FROM iam_legacy_role_mappings WHERE role_id = ?",
                        role.id()
                );
                for (Map<String, Object> m : rows) {
                    mappings.add(new LegacyMappingSummary(
                            ((Number) m.get("id")).longValue(),
                            String.valueOf(m.get("source")),
                            String.valueOf(m.get("legacy_code")),
                            String.valueOf(m.get("verification_state")),
                            String.valueOf(m.get("lifecycle"))
                    ));
                }
            } catch (Exception ignored) {
                // Ignore
            }
        }

        return new RoleDependencyAnalysis(
                parents,
                children,
                sodRules,
                mappings,
                0L,
                0L,
                "BLOCKED_NO_GO_M16_M17"
        );
    }

    private List<RolePermissionEntry> resolveRolePermissions(SystemRoleSummary role) {
        // Modules 16-17 role-permission authority is NO-GO; expose matching domain catalog permissions as UNVERIFIED_DISCOVERY
        String classification = role.classification().toLowerCase(Locale.ROOT);
        return permissionRegistryService.definitions().stream()
                .filter(p -> p.namespace().equalsIgnoreCase(classification) || p.owningDomain().equalsIgnoreCase(classification))
                .limit(20)
                .map(p -> new RolePermissionEntry(
                        p.key(),
                        p.sourceType().name(),
                        "UNVERIFIED_CATALOG_DISCOVERY",
                        false,
                        null
                ))
                .toList();
    }

    private RoleImpactAssessment assessImpact(
            SystemRoleSummary role,
            String operation,
            RoleAssignmentStats stats,
            RoleDependencyAnalysis deps
    ) {
        boolean blocked = role.protectedRole() || role.reservedSystemRole();
        String blocker = blocked
                ? "Protected or reserved system role cannot be mutated via administrative workflow."
                : "Publishing/activation remains gated by IAM-R1..IAM-R6 NO-GO controls.";
        List<String> warnings = new ArrayList<>();
        if (role.protectedRole() || role.reservedSystemRole()) {
            warnings.add("Protected/reserved role restriction active");
        }
        if (stats.activeCount() > 0 || stats.enumUserCount() > 0) {
            warnings.add("Role is currently referenced by " + (stats.activeCount() + stats.enumUserCount()) + " identity assignment(s)");
        }
        if (!deps.childRoles().isEmpty()) {
            warnings.add("Role has " + deps.childRoles().size() + " dependent child role(s) in role hierarchy");
        }
        if (!deps.sodConflictingRules().isEmpty()) {
            warnings.add("Role participates in " + deps.sodConflictingRules().size() + " active SoD rule(s)");
        }
        return new RoleImpactAssessment(
                role.id(),
                role.canonicalId(),
                operation,
                role.protectedRole(),
                role.reservedSystemRole(),
                blocked,
                blocker,
                stats.activeCount(),
                stats.enumUserCount(),
                deps.childRoles().size(),
                deps.sodConflictingRules().size(),
                warnings
        );
    }

    private List<RoleVersionEntry> loadRoleVersions(long roleId) {
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT revision, snapshot, actor_id, reason, created_at FROM iam_canonical_role_versions WHERE role_id = ? ORDER BY revision DESC",
                    roleId
            );
            return rows.stream().map(r -> new RoleVersionEntry(
                    ((Number) r.get("revision")).longValue(),
                    String.valueOf(r.get("snapshot")),
                    securityService.maskActorId(r.get("actor_id") != null ? ((Number) r.get("actor_id")).longValue() : null),
                    String.valueOf(r.get("reason")),
                    toInstant(r.get("created_at"))
            )).toList();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private Comparator<SystemRoleSummary> buildComparator(String sortBy, String sortDir) {
        Comparator<SystemRoleSummary> cmp = switch (sortBy == null ? "canonicalId" : sortBy) {
            case "lifecycle" -> Comparator.comparing(SystemRoleSummary::lifecycle);
            case "classification" -> Comparator.comparing(SystemRoleSummary::classification);
            case "scopeType" -> Comparator.comparing(SystemRoleSummary::scopeType);
            case "activeAssignmentsCount" -> Comparator.comparingLong(SystemRoleSummary::activeAssignmentsCount);
            default -> Comparator.comparing(SystemRoleSummary::canonicalId);
        };
        if ("desc".equalsIgnoreCase(sortDir)) {
            cmp = cmp.reversed();
        }
        return cmp;
    }

    private long safeCount(String sql, Object... args) {
        try {
            Long val = jdbcTemplate.queryForObject(sql, Long.class, args);
            return val != null ? val : 0L;
        } catch (Exception ex) {
            return 0L;
        }
    }

    private Instant toInstant(Object val) {
        if (val instanceof Timestamp ts) {
            return ts.toInstant();
        }
        if (val instanceof Instant inst) {
            return inst;
        }
        return null;
    }

    private String nextRequestCode() {
        return "IAM-RCR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private RoleChangeRequestResponse toResponse(IamAdminRoleChangeRequestEntity e) {
        return new RoleChangeRequestResponse(
                e.getId(),
                e.getRequestCode(),
                e.getRequestType(),
                e.getTargetRoleId(),
                e.getSourceRoleId(),
                e.getTenantId(),
                e.getScopeType(),
                e.getNamespace(),
                e.getRoleCode(),
                e.getClassification(),
                e.getOwner(),
                e.getProvenance(),
                e.getDescription(),
                e.isProtectedRole(),
                e.getTargetLifecycle(),
                e.getJustification(),
                e.getImpactSummary(),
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
                e.getExpectedRoleVersion(),
                e.getRequestedAt(),
                e.getApprovedAt(),
                e.getPublishedAt(),
                e.getVersion()
        );
    }

    private ActivityItem toActivityItem(IamAdminActivityHistoryEntity e) {
        return new ActivityItem(
                e.getEventCode(),
                "IAM_M51",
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
}
