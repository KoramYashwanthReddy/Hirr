package com.hyrrapp.common.iam.matrix;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class IamMatrixModels {
    private IamMatrixModels() {
    }

    public enum MatrixCellState {
        DIRECT_ALLOW,
        INHERITED_ALLOW,
        EXPLICIT_DENY,
        PROTECTED_BLOCKED,
        CONDITIONAL,
        UNASSIGNED,
        UNRESOLVED
    }

    public enum ChangeRequestKind {
        BULK_MATRIX_MAPPING,
        PERMISSION_METADATA,
        HIERARCHY_CHANGE,
        BUNDLE_CHANGE
    }

    public enum ChangeRequestStatus {
        PENDING_APPROVAL,
        APPROVED,
        PUBLISHED,
        EXECUTION_BLOCKED,
        REJECTED,
        CANCELLED
    }

    public record CatalogSummary(
            long totalPermissions,
            long protectedPermissions,
            long nonDelegablePermissions,
            long conditionalPermissions,
            long bundlesCount,
            Map<String, Long> byDomain,
            Map<String, Long> byLifecycle,
            String authorityStatus
    ) {
    }

    public record PermissionCatalogItem(
            String canonicalId,
            String permissionKey,
            String namespace,
            String resource,
            String action,
            String domain,
            String sensitivity,
            String lifecycleStatus,
            boolean protectedPermission,
            boolean nonDelegable,
            boolean conditional,
            String conditionalRule,
            String description,
            String provenance,
            long assignedRoleCount,
            long bundleCount,
            long version
    ) {
    }

    public record PermissionBundleSummary(
            Long id,
            String bundleCode,
            String bundleType,
            String name,
            String domain,
            String status,
            String description,
            List<String> permissionKeys
    ) {
    }

    public record PermissionCatalogDetail(
            PermissionCatalogItem item,
            List<String> dependencyKeys,
            List<String> conflictKeys,
            List<String> associatedRoles,
            List<PermissionBundleSummary> bundles,
            List<AuditEventSummary> auditHistory
    ) {
    }

    public record AuditEventSummary(
            String eventCode,
            String actorIdMasked,
            String actorRole,
            String actionType,
            String targetType,
            String targetId,
            String outcome,
            String reason,
            Instant occurredAt
    ) {
    }

    public record HierarchyNode(
            String canonicalRoleId,
            String label,
            int depth,
            boolean protectedRole,
            boolean multipleInheritance,
            List<String> parentRoles,
            List<String> childRoles,
            long directPermissionCount,
            long inheritedPermissionCount
    ) {
    }

    public record HierarchyEdge(
            String inheritingRole,
            String inheritedRole,
            String relationshipType,
            String scope
    ) {
    }

    public record RoleHierarchyGraphResponse(
            String rootRole,
            int maxDepth,
            boolean truncated,
            boolean circularDependencyDetected,
            List<String> warnings,
            List<HierarchyNode> nodes,
            List<HierarchyEdge> edges
    ) {
    }

    public record RoleHierarchyComparison(
            String leftRole,
            String rightRole,
            List<String> leftAncestors,
            List<String> rightAncestors,
            List<String> sharedAncestors,
            List<String> leftDirectPermissions,
            List<String> rightDirectPermissions,
            List<String> leftInheritedPermissions,
            List<String> rightInheritedPermissions
    ) {
    }

    public record MatrixCell(
            String roleId,
            String permissionKey,
            MatrixCellState state,
            boolean configured,
            boolean effective,
            boolean protectedPermission,
            boolean conditional,
            String inheritedFromRole,
            String conditionalExpression,
            String note
    ) {
    }

    public record MatrixPermissionRow(
            String permissionKey,
            String domain,
            String namespace,
            String resource,
            String action,
            boolean protectedPermission,
            boolean nonDelegable,
            Map<String, MatrixCell> cellsByRole
    ) {
    }

    public record RolePermissionMatrixResponse(
            List<String> roles,
            List<MatrixPermissionRow> rows,
            int page,
            int size,
            long totalPermissions,
            int totalPages,
            String configuredVsEffectiveNotice,
            boolean mutationsBlockedByNoGo
    ) {
    }

    public record RoleToRoleComparison(
            String leftRole,
            String rightRole,
            List<String> onlyLeft,
            List<String> onlyRight,
            List<String> shared,
            List<String> explicitDenies
    ) {
    }

    public record MappingProposalItem(
            @NotBlank String canonicalRoleId,
            @NotBlank String permissionKey,
            @NotBlank String mappingEffect,
            String conditionalExpression
    ) {
    }

    public record MappingImpactPreview(
            int totalChanges,
            int blockedProtectedCount,
            int dependencyWarningsCount,
            int conflictWarningsCount,
            boolean executionBlockedByNoGo,
            List<String> warnings,
            List<String> blockers
    ) {
    }

    public record BulkMappingChangeRequest(
            Long tenantId,
            @NotEmpty List<MappingProposalItem> items,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record PermissionMetadataChangeRequest(
            Long tenantId,
            @NotBlank String permissionKey,
            @NotBlank String lifecycleStatus,
            boolean nonDelegable,
            String conditionalRule,
            List<String> dependencyKeys,
            List<String> conflictKeys,
            @NotBlank @Size(max = 1000) String description,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record HierarchyChangeRequest(
            Long tenantId,
            @NotBlank String inheritingRole,
            @NotBlank String inheritedRole,
            @NotBlank String relationshipType,
            String scope,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record MatrixDecisionRequest(
            long expectedVersion,
            boolean approve,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record MatrixPublishRequest(
            long expectedVersion,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record MatrixChangeRequestResponse(
            Long id,
            String requestCode,
            ChangeRequestKind requestKind,
            Long tenantId,
            String scopeType,
            String targetIdentifier,
            String impactSummary,
            String justification,
            String requestedState,
            String approvedState,
            String publishedState,
            String effectiveState,
            ChangeRequestStatus status,
            Long requesterId,
            Long approverId,
            Long executorId,
            String decisionReason,
            String executionBlockerReason,
            String correlationId,
            Instant requestedAt,
            Instant approvedAt,
            Instant publishedAt,
            long version
    ) {
    }
}
