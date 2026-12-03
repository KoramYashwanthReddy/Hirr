package com.hyrrapp.common.iam.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class IamAdminModels {
    private IamAdminModels() {
    }

    public enum DataAvailability {
        AVAILABLE,
        UNAVAILABLE,
        UNVERIFIED
    }

    public enum RoleChangeRequestType {
        CREATE_ROLE,
        CLONE_ROLE,
        UPDATE_METADATA,
        TRANSITION_LIFECYCLE
    }

    public enum RoleChangeRequestStatus {
        PENDING_APPROVAL,
        APPROVED,
        PUBLISHED,
        EXECUTION_BLOCKED,
        REJECTED,
        CANCELLED
    }

    public record MetricCard(
            String key,
            String label,
            long value,
            DataAvailability availability,
            String detail
    ) {
    }

    public record StatusCount(String status, long count) {
    }

    public record ExecutiveOverview(
            long totalIdentities,
            List<StatusCount> accountStatusDistribution,
            long systemRoleEnumCount,
            long companyRoleEnumCount,
            long persistedCanonicalRoleCount,
            long protectedRoleCount,
            List<StatusCount> canonicalRoleLifecycleDistribution,
            long permissionInventoryCount,
            long activeAssignments,
            long expiredAssignments,
            long revokedAssignments,
            long activePrivilegedSessions,
            long pendingElevationRequests,
            long eligiblePrivilegedPrincipals,
            long pendingGovernanceApprovals,
            long openRiskFindings,
            long criticalRiskFindings,
            long complianceControlsVerified,
            long complianceControlsUnverified,
            DataAvailability assignmentAvailability,
            DataAvailability privilegedAccessAvailability,
            DataAvailability riskAndComplianceAvailability,
            List<ActivityItem> recentAdministrativeActivity
    ) {
    }

    public record GovernanceOverview(
            long activeCertificationCampaigns,
            long pendingCertificationItems,
            long completedCertificationCampaigns,
            long openRemediationCases,
            long escalatedRemediationCases,
            long activeGovernanceExceptions,
            long expiringGovernanceExceptions,
            long openSodConflicts,
            long activeSodRules,
            long activeTemporalGrants,
            long expiringTemporalGrants24h,
            long pendingTemporalRequests,
            long openJmlCases,
            long unverifiedLegacyMappings,
            long unverifiedComplianceControls,
            List<String> securityVerificationBlockers,
            DataAvailability certificationAvailability,
            DataAvailability remediationAvailability,
            DataAvailability sodAvailability,
            DataAvailability temporalAvailability
    ) {
    }

    public record RecoveryGateStatus(
            String gateId,
            String title,
            String status,
            String detail
    ) {
    }

    public record OperationalOverview(
            String authorizationServiceHealth,
            String canonicalRegistryReadiness,
            String policyEnforcementStatus,
            String revocationInvalidationHealth,
            String integrationReadiness,
            String productionActivationDecision,
            boolean delegationEnabled,
            boolean redisEnabled,
            long pendingOutboxEvents,
            long failedOutboxEvents,
            long activeGovernanceEnrollments,
            List<RecoveryGateStatus> iamRecoveryGates,
            List<String> blockers
    ) {
    }

    public record ActivityItem(
            String eventCode,
            String source,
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

    public record IamAdminDashboardResponse(
            Instant generatedAt,
            Long tenantId,
            String scopeMode,
            boolean readOnlyActor,
            boolean mutationsBlockedByNoGo,
            ExecutiveOverview executive,
            GovernanceOverview governance,
            OperationalOverview operational
    ) {
    }

    public record SystemRoleSummary(
            Long id,
            String canonicalId,
            String namespace,
            String roleCode,
            Long tenantId,
            String scopeType,
            String classification,
            String owner,
            String provenance,
            String description,
            boolean protectedRole,
            boolean reservedSystemRole,
            String lifecycle,
            String requestedState,
            String approvedState,
            String publishedState,
            String effectiveState,
            long version,
            long activeAssignmentsCount,
            long legacyMappingCount,
            String sourceKind,
            Instant createdAt
    ) {
    }

    public record RolePermissionEntry(
            String permissionKey,
            String source,
            String status,
            boolean inherited,
            String inheritedFromRole
    ) {
    }

    public record RoleDependencyAnalysis(
            List<String> parentRoles,
            List<String> childRoles,
            List<String> sodConflictingRules,
            List<LegacyMappingSummary> legacyMappings,
            long directPermissionCount,
            long inheritedPermissionCount,
            String permissionResolutionStatus
    ) {
    }

    public record LegacyMappingSummary(
            Long id,
            String source,
            String legacyCode,
            String verificationState,
            String lifecycle
    ) {
    }

    public record RoleAssignmentStats(
            long activeCount,
            long pendingCount,
            long expiredCount,
            long revokedCount,
            long enumUserCount
    ) {
    }

    public record AssignedIdentitySummary(
            Long principalId,
            String maskedEmail,
            String displayLabel,
            String primaryRole,
            boolean accountEnabled,
            String assignmentStatus,
            String scopeType,
            Instant effectiveAt
    ) {
    }

    public record RoleVersionEntry(
            long revision,
            String snapshotJson,
            String actorIdMasked,
            String reason,
            Instant createdAt
    ) {
    }

    public record RoleVersionComparison(
            long roleId,
            String canonicalId,
            long baseRevision,
            long targetRevision,
            String baseSnapshotJson,
            String targetSnapshotJson,
            List<FieldDiff> differences
    ) {
    }

    public record FieldDiff(
            String field,
            String beforeValue,
            String afterValue
    ) {
    }

    public record RoleImpactAssessment(
            Long roleId,
            String canonicalId,
            String proposedOperation,
            boolean protectedRole,
            boolean reservedSystemRole,
            boolean mutationBlocked,
            String blockerReason,
            long affectedActiveAssignments,
            long affectedEnumUsers,
            long dependentChildRoles,
            long relatedSodRules,
            List<String> warnings
    ) {
    }

    public record SystemRoleDetailResponse(
            SystemRoleSummary summary,
            RoleAssignmentStats assignmentStats,
            RoleDependencyAnalysis dependencies,
            List<RolePermissionEntry> permissions,
            RoleImpactAssessment impactPreview,
            List<RoleVersionEntry> versions,
            List<RoleChangeRequestResponse> governanceRequests,
            List<ActivityItem> auditTimeline
    ) {
    }

    public record RoleChangeRequestResponse(
            Long id,
            String requestCode,
            RoleChangeRequestType requestType,
            Long targetRoleId,
            Long sourceRoleId,
            Long tenantId,
            String scopeType,
            String namespace,
            String roleCode,
            String classification,
            String owner,
            String provenance,
            String description,
            boolean protectedRole,
            String targetLifecycle,
            String justification,
            String impactSummary,
            String requestedState,
            String approvedState,
            String publishedState,
            String effectiveState,
            RoleChangeRequestStatus status,
            Long requesterId,
            Long approverId,
            Long executorId,
            String decisionReason,
            String executionBlockerReason,
            String correlationId,
            Long expectedRoleVersion,
            Instant requestedAt,
            Instant approvedAt,
            Instant publishedAt,
            long version
    ) {
    }

    public record CreateRoleChangeRequest(
            @NotBlank @Size(max = 60) String namespace,
            @NotBlank @Size(max = 80) String roleCode,
            Long tenantId,
            @NotBlank @Size(max = 80) String classification,
            @NotBlank @Size(max = 160) String owner,
            @NotBlank @Size(max = 500) String provenance,
            @NotBlank @Size(max = 1000) String description,
            boolean protectedRole,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record CloneRoleChangeRequest(
            @NotBlank @Size(max = 60) String namespace,
            @NotBlank @Size(max = 80) String roleCode,
            Long tenantId,
            @Size(max = 80) String classification,
            @Size(max = 160) String owner,
            @NotBlank @Size(max = 500) String provenance,
            @Size(max = 1000) String description,
            boolean protectedRole,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record UpdateRoleMetadataChangeRequest(
            long expectedRoleVersion,
            @NotBlank @Size(max = 1000) String description,
            @NotBlank @Size(max = 500) String provenance,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record LifecycleRoleChangeRequest(
            long expectedRoleVersion,
            @NotBlank @Size(max = 20) String targetLifecycle,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record DecisionRequest(
            long expectedVersion,
            boolean approve,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record PublishRequest(
            long expectedVersion,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record RoleCapabilitySummary(
            String role,
            boolean canViewDashboard,
            boolean canViewRoleDirectory,
            boolean canRequestRoleChanges,
            boolean canApproveRoleChanges,
            boolean canPublishRoleChanges,
            boolean readOnly,
            boolean mutationsBlockedByNoGo,
            List<String> blockers,
            Map<String, String> stateSeparation
    ) {
    }
}
