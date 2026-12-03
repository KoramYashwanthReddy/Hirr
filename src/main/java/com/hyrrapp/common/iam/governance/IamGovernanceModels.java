package com.hyrrapp.common.iam.governance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class IamGovernanceModels {
    private IamGovernanceModels() {
    }

    public enum PolicyRequestKind {
        POLICY_CREATE,
        POLICY_UPDATE,
        POLICY_PUBLISH,
        POLICY_ROLLBACK
    }

    public enum PolicyRequestStatus {
        PENDING_APPROVAL,
        APPROVED,
        PUBLISHED,
        EXECUTION_BLOCKED,
        REJECTED,
        CANCELLED
    }

    public record GovernanceHubDashboard(
            Long tenantId,
            boolean readOnlyActor,
            boolean activationBlockedByNoGo,
            long policyVersionsCount,
            long pendingPolicyRequests,
            long myPendingAccessRequests,
            long unifiedPendingApprovals,
            long activePamSessions,
            long activeTemporalGrants,
            long activeCertificationCampaigns,
            long openRemediationCases,
            long activeGovernanceExceptions,
            String phase11ImplementationReadiness,
            String phase11ProductionReadiness,
            List<String> blockers
    ) {
    }

    public record PolicyVersionSummary(
            String policyKey,
            String version,
            String status,
            String enforcementMode,
            String scope,
            String summary,
            boolean effectiveInRuntime,
            Instant updatedAt
    ) {
    }

    public record PolicySimulationRequest(
            Long tenantId,
            @NotBlank String policyKey,
            @NotBlank String candidateVersion,
            @NotBlank String subjectRole,
            @NotBlank String targetPermission
    ) {
    }

    public record PolicySimulationResponse(
            String policyKey,
            String candidateVersion,
            boolean isolatedFromLiveRuntime,
            String simulatedOutcome,
            List<String> conflictWarnings,
            List<String> notes
    ) {
    }

    public record PolicyVersionComparison(
            String policyKey,
            String baseVersion,
            String targetVersion,
            String baseStatus,
            String targetStatus,
            List<String> differences
    ) {
    }

    public record CreatePolicyChangeRequest(
            Long tenantId,
            @NotNull PolicyRequestKind requestKind,
            @NotBlank @Size(max = 120) String policyKey,
            @NotBlank @Size(max = 64) String targetVersion,
            String conditionsJson,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record PolicyDecisionRequest(
            long expectedVersion,
            boolean approve,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record PolicyPublishRequest(
            long expectedVersion,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record PolicyChangeRequestResponse(
            Long id,
            String requestCode,
            Long tenantId,
            String scopeType,
            PolicyRequestKind requestKind,
            String policyKey,
            String targetVersion,
            String impactSummary,
            String justification,
            String requestedState,
            String approvedState,
            String publishedState,
            String effectiveState,
            PolicyRequestStatus status,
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

    public record UnifiedApprovalItem(
            String sourceModule,
            Long requestId,
            String requestCode,
            String kind,
            String targetSummary,
            Long tenantId,
            Long requesterId,
            String status,
            long version,
            Instant requestedAt
    ) {
    }

    public record BulkApprovalDecisionItem(
            @NotBlank String sourceModule,
            @NotNull Long requestId,
            long expectedVersion
    ) {
    }

    public record BulkApprovalRequest(
            @NotEmpty List<BulkApprovalDecisionItem> items,
            boolean approve,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record BulkApprovalResult(
            int totalRequested,
            int succeeded,
            int failed,
            List<String> results
    ) {
    }
}
