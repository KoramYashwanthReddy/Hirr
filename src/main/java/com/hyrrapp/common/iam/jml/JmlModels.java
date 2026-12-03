package com.hyrrapp.common.iam.jml;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

public final class JmlModels {
    private JmlModels() { }

    public enum JmlCaseType { JOINER, MOVER, LEAVER, REHIRE }
    public enum JmlScopeType { PLATFORM, COMPANY }
    public enum IdentityCategory { EMPLOYEE, COMPANY_MEMBER, RECRUITER, SUPPORT_PERSONNEL, ADMINISTRATOR }
    public enum JmlCaseStatus {
        DRAFT, PENDING_APPROVAL, APPROVED, SCHEDULED, PROVISIONING_BLOCKED,
        IN_PROGRESS, COMPLETED, PARTIAL_FAILURE, FAILED, VERIFIED, REJECTED, CANCELLED
    }
    public enum JmlTaskType {
        VERIFY_IDENTITY, VERIFY_MEMBERSHIP, SOD_CHECK, REVOKE_OBSOLETE_ACCESS,
        PROVISION_ACCESS, REVOKE_TEMPORAL_ACCESS, REVOKE_PRIVILEGED_SESSIONS,
        INVALIDATE_TOKENS, REASSIGN_OWNERSHIP, VERIFY_OFFBOARDING
    }
    public enum JmlTaskStatus { PENDING, BLOCKED, COMPLETED, FAILED, SKIPPED }

    public record CreateJmlCaseRequest(
            @NotNull JmlCaseType caseType,
            @NotNull @Positive Long principalId,
            @NotNull JmlScopeType scopeType,
            @Positive Long tenantId,
            @NotNull IdentityCategory identityCategory,
            @Size(max = 120) String department,
            @Size(max = 120) String team,
            @Size(max = 120) String workspace,
            List<String> proposedRoles,
            List<String> proposedPermissions,
            @NotNull Instant effectiveAt,
            @Positive Long reassignmentTargetId,
            @NotBlank @Size(max = 500) String justification,
            @Size(max = 120) String idempotencyKey,
            @Min(1) Long eventSequence
    ) { }

    public record ApproveJmlCaseRequest(
            @NotBlank @Size(max = 160) String approvalReference,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record RejectJmlCaseRequest(
            @NotBlank @Size(max = 500) String reason,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record VerifyJmlCaseRequest(
            @NotBlank @Size(max = 500) String notes,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record JmlTaskResponse(
            Long id, int taskOrder, JmlTaskType taskType, String targetIdentifier,
            JmlTaskStatus status, int attemptCount, int maxAttempts, String lastError, Instant executedAt
    ) { }

    public record JmlCaseResponse(
            Long id, JmlCaseType caseType, Long principalId, Long requesterId, Long tenantId,
            JmlScopeType scopeType, IdentityCategory identityCategory, String department, String team,
            String workspace, List<String> currentRoles, List<String> proposedRoles,
            List<String> currentPermissions, List<String> proposedPermissions,
            List<String> removedRoles, List<String> removedPermissions,
            JmlCaseStatus status, Instant effectiveAt, Long approvedBy, Instant approvedAt,
            String approvalReference, Instant executedAt, Long verifiedBy, Instant verifiedAt,
            Long reassignmentTargetId, String justification, long eventSequence,
            long securityRevision, long version, Instant createdAt, List<JmlTaskResponse> tasks
    ) { }

    public record JmlHistoryResponse(
            Long id, Long caseId, Long principalId, Long tenantId, String eventType,
            String previousStatus, String newStatus, Long actorId, String actorUsername,
            String details, long securityRevision, Instant createdAt
    ) { }

    public record JmlDashboardResponse(
            long pendingApprovalCount,
            long scheduledCount,
            long provisioningBlockedCount,
            long partialOrFailedCount,
            long completedCount,
            long verifiedCount,
            long joinerCount,
            long moverCount,
            long leaverCount,
            boolean delegationEnabled,
            List<String> delegationBlockers
    ) { }
}
