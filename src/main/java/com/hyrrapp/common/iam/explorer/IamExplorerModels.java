package com.hyrrapp.common.iam.explorer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class IamExplorerModels {
    private IamExplorerModels() {
    }

    public enum IdentityClassification {
        HUMAN,
        ADMINISTRATIVE,
        SERVICE_ACCOUNT,
        MACHINE
    }

    public enum EffectiveDecisionState {
        ALLOW,
        DENY,
        CONDITIONAL,
        UNRESOLVED,
        NOT_ASSIGNED
    }

    public enum AssignmentRequestKind {
        ROLE_ASSIGNMENT,
        PERMISSION_GRANT,
        BULK_ASSIGNMENT,
        RENEWAL,
        REVOCATION
    }

    public enum AssignmentRequestStatus {
        PENDING_APPROVAL,
        APPROVED,
        ACTIVE,
        PROVISIONING_BLOCKED,
        EXPIRED,
        REVOKED,
        REJECTED,
        CANCELLED
    }

    public record IdentitySummary(
            Long principalId,
            String displayName,
            String maskedEmail,
            String primaryRole,
            IdentityClassification classification,
            boolean active,
            boolean deleted,
            String department,
            String title,
            long activeRoleAssignments,
            long companyMemberships,
            long openRiskFindings
    ) {
    }

    public record CompanyMembershipSummary(
            Long companyId,
            String companyName,
            String companyRole,
            String status
    ) {
    }

    public record RoleAssignmentDetail(
            Long id,
            String canonicalRole,
            String scopeType,
            Long tenantId,
            String status,
            String source,
            boolean inherited,
            String inheritedFrom,
            Instant effectiveAt
    ) {
    }

    public record TemporalOrPamSummary(
            String kind,
            String referenceCode,
            String target,
            String status,
            Instant expiresAt
    ) {
    }

    public record IdentityAuditItem(
            String eventCode,
            String actorIdMasked,
            String actorRole,
            String actionType,
            String targetId,
            String outcome,
            String reason,
            Instant occurredAt
    ) {
    }

    public record IdentityAccessDetail(
            IdentitySummary summary,
            String workLocation,
            String timezone,
            List<CompanyMembershipSummary> memberships,
            List<RoleAssignmentDetail> roleAssignments,
            List<TemporalOrPamSummary> temporalAndPrivilegedAccess,
            long openSodConflicts,
            long openRiskFindings,
            List<AssignmentRequestResponse> pendingRequests,
            List<IdentityAuditItem> accessHistory
    ) {
    }

    public record IdentityComparisonResponse(
            Long leftPrincipalId,
            Long rightPrincipalId,
            List<String> sharedRoles,
            List<String> onlyLeftRoles,
            List<String> onlyRightRoles,
            List<String> sharedPermissions,
            List<String> onlyLeftPermissions,
            List<String> onlyRightPermissions
    ) {
    }

    public record EffectivePermissionEntry(
            String permissionKey,
            String domain,
            String namespace,
            EffectiveDecisionState decisionState,
            boolean direct,
            boolean inherited,
            List<String> inheritancePath,
            boolean explicitDeny,
            boolean conditional,
            boolean protectedPermission,
            String scopeType,
            Long tenantId,
            String sourceReference,
            String explanation,
            Instant expiresAt
    ) {
    }

    public record EffectiveAccessAnalysisResponse(
            Long principalId,
            String maskedEmail,
            Long tenantId,
            String scopeType,
            String resolutionStatus,
            String policyVersion,
            String authorizationRevision,
            String evidenceCompleteness,
            boolean authoritativeAllowBlockedByNoGo,
            Map<String, List<EffectivePermissionEntry>> groupedByDomain,
            List<EffectivePermissionEntry> entries,
            List<String> evaluationNotes
    ) {
    }

    public record AccessSimulationRequest(
            @NotNull Long principalId,
            Long tenantId,
            List<String> proposedRoles,
            List<String> proposedPermissions
    ) {
    }

    public record AccessSimulationResponse(
            Long principalId,
            List<String> currentAllowKeys,
            List<String> proposedAllowKeys,
            List<String> newlyGrantedKeys,
            List<String> blockedOrDeniedKeys,
            List<String> warnings
    ) {
    }

    public record CreateAssignmentRequest(
            @NotNull Long targetPrincipalId,
            Long tenantId,
            @NotBlank String scopeType,
            String resourceScope,
            @NotNull AssignmentRequestKind requestKind,
            @NotBlank @Size(max = 180) String targetRoleOrPermission,
            Instant expiresAt,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record BulkAssignmentRequest(
            @NotEmpty List<CreateAssignmentRequest> items,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record AssignmentImpactPreview(
            Long targetPrincipalId,
            String targetRoleOrPermission,
            boolean protectedTarget,
            boolean selfAssignment,
            boolean membershipValid,
            String grantBoundaryStatus,
            List<String> sodWarnings,
            List<String> blockers
    ) {
    }

    public record AssignmentDecisionRequest(
            long expectedVersion,
            boolean approve,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record AssignmentExecuteRequest(
            long expectedVersion,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record AssignmentRequestResponse(
            Long id,
            String requestCode,
            AssignmentRequestKind requestKind,
            Long targetPrincipalId,
            Long tenantId,
            String scopeType,
            String resourceScope,
            String targetRoleOrPermission,
            String impactSummary,
            List<String> sodWarnings,
            String grantBoundaryStatus,
            String justification,
            Instant expiresAt,
            String requestedState,
            String approvedState,
            String provisioningState,
            String effectiveState,
            AssignmentRequestStatus status,
            Long requesterId,
            Long approverId,
            Long executorId,
            String decisionReason,
            String executionBlockerReason,
            String correlationId,
            Instant requestedAt,
            Instant approvedAt,
            Instant executedAt,
            long version
    ) {
    }
}
