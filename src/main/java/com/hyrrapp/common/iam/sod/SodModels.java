package com.hyrrapp.common.iam.sod;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

public final class SodModels {
    private SodModels() { }

    public enum SodRuleType { STATIC_ROLE, STATIC_PERMISSION, DYNAMIC_SESSION, HISTORICAL_TRANSACTION }
    public enum SodScopeType { PLATFORM, COMPANY, RESOURCE }
    public enum EnforcementMode { BLOCK, INVESTIGATE }
    public enum SodRuleStatus { DRAFT, ACTIVE, SUSPENDED, REVOKED }
    public enum ActionClassification { STANDARD, SENSITIVE, PRIVILEGED }
    public enum DualControlStatus {
        PENDING_APPROVAL, APPROVED_READY, EXECUTION_BLOCKED,
        EXECUTED, REJECTED, CANCELLED, EXPIRED
    }
    public enum ApprovalDecision { APPROVE, REJECT }
    public enum ConflictStatus { OPEN, UNDER_INVESTIGATION, REMEDIATED, WAIVED_BLOCKED }

    public record CreateSodRuleRequest(
            @NotBlank @Size(max = 64) String ruleCode,
            @NotNull SodRuleType ruleType,
            @NotBlank @Size(max = 180) String subjectA,
            @NotBlank @Size(max = 180) String subjectB,
            @NotNull SodScopeType scopeType,
            @Positive Long tenantId,
            EnforcementMode enforcementMode,
            @NotBlank @Size(max = 40) String policyVersion,
            @NotBlank @Size(max = 160) String approvalReference
    ) { }

    public record SodRuleResponse(
            Long id, String ruleCode, SodRuleType ruleType, String subjectA, String subjectB,
            SodScopeType scopeType, Long tenantId, EnforcementMode enforcementMode,
            String policyVersion, String approvalReference, SodRuleStatus status,
            Long createdBy, Long approvedBy, long version, Instant createdAt
    ) { }

    public record SensitiveActionResponse(
            Long id, String actionCode, String actionName, ActionClassification classification,
            int requiredApprovers, boolean requiresSecurityGovernance, String policyVersion, String status
    ) { }

    public record CreateDualControlRequest(
            @NotBlank @Size(max = 80) String actionCode,
            @NotNull SodScopeType scopeType,
            @Positive Long tenantId,
            @Size(max = 64) String resourceType,
            @Size(max = 120) String resourceId,
            @Positive Long targetPrincipalId,
            @NotBlank String parametersJson,
            @NotBlank @Size(max = 40) String policyVersion,
            @Min(5) @Max(10080) Integer ttlMinutes,
            @Size(max = 120) String idempotencyKey
    ) { }

    public record DualControlApprovalInput(
            @NotNull ApprovalDecision decision,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 128) String expectedIntentDigest,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record ExecuteDualControlInput(
            @NotBlank @Size(max = 128) String expectedIntentDigest,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record DualControlApprovalResponse(
            Long id, Long approverId, String canonicalPersonKey, String approverRole,
            boolean securityGovernance, ApprovalDecision decision, String justification, Instant decidedAt
    ) { }

    public record DualControlRequestResponse(
            Long id, String actionCode, ActionClassification classification, SodScopeType scopeType,
            Long tenantId, String resourceType, String resourceId, Long makerId, Long targetPrincipalId,
            Long issuerId, String parametersJson, String intentDigest, String policyVersion,
            int requiredApprovals, int receivedApprovals, boolean requiresSecurityGovernance,
            boolean securityGovernanceApproved, DualControlStatus status, Instant expiresAt,
            Instant executedAt, String executionResult, long securityRevision, long version,
            Instant createdAt, List<DualControlApprovalResponse> approvals
    ) { }

    public record SodConflictResponse(
            Long id, Long ruleId, SodRuleType conflictType, Long principalId, Long tenantId,
            Long dualControlRequestId, String subjectA, String subjectB, ConflictStatus status,
            Instant detectedAt, Long investigatorId, String remediationNotes, Instant resolvedAt, long version
    ) { }

    public record RemediateConflictInput(
            @NotNull ConflictStatus targetStatus,
            @NotBlank @Size(max = 1000) String notes,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record SodHistoryResponse(
            Long id, Long requestId, Long conflictId, Long principalId, Long tenantId,
            String eventType, String previousStatus, String newStatus, Long actorId,
            String actorUsername, String details, long securityRevision, Instant createdAt
    ) { }

    public record SodDashboardResponse(
            long activeRulesCount,
            long openConflictsCount,
            long underInvestigationCount,
            long pendingApprovalCount,
            long approvedReadyCount,
            long executionBlockedCount,
            long executedCount,
            long rejectedOrExpiredCount,
            boolean delegationEnabled,
            List<String> delegationBlockers
    ) { }

    public record ModuleReadinessItem(
            String module,
            String implementationReadiness,
            String activationReadiness,
            List<String> blockers
    ) { }

    public record Phase09ReadinessResponse(
            String phase,
            String implementationReadiness,
            String productionActivationReadiness,
            boolean delegationEnabled,
            boolean redisEnabled,
            List<ModuleReadinessItem> modules,
            List<String> remainingRecoveryDependencies
    ) { }
}
