package com.hyrrapp.common.iam.temporal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class TemporalAccessModels {
    private TemporalAccessModels() { }

    public enum AccessTier { STANDARD, SENSITIVE, JIT_PROTECTED, BREAK_GLASS }
    public enum TemporalScopeType { PLATFORM, COMPANY, RESOURCE, ORGANIZATION }
    public enum TargetType { ROLE, PERMISSION }
    public enum GrantEffect { ALLOW, DENY }
    public enum RequestKind { NEW, RENEWAL, EXTENSION }
    public enum TemporalStatus {
        DRAFT, PENDING_APPROVAL, APPROVED, ACTIVATION_BLOCKED,
        SCHEDULED, ACTIVE, EXPIRING_SOON, EXPIRED, REVOKED, CANCELLED, REJECTED
    }

    public record CreateTemporalAccessRequest(
            @NotNull @Positive Long principalId,
            @NotNull TemporalScopeType scopeType,
            @Positive Long tenantId,
            @Size(max = 64) String resourceType,
            @Size(max = 120) String resourceId,
            @Size(max = 120) String organizationUnit,
            @NotNull TargetType targetType,
            @NotBlank @Size(max = 180) String canonicalIdentifier,
            GrantEffect grantEffect,
            @NotNull AccessTier accessTier,
            @NotNull Instant effectiveFrom,
            @NotNull Instant expiresAt,
            @NotBlank @Size(max = 500) String justification,
            @Positive Long linkedAccessRequestId,
            @Size(max = 120) String idempotencyKey,
            Boolean submitImmediately
    ) { }

    public record ApproveTemporalAccessRequest(
            @NotBlank @Size(max = 160) String approvalReference,
            @NotNull @PositiveOrZero Long expectedVersion,
            @Size(max = 500) String justification
    ) { }

    public record RejectTemporalAccessRequest(
            @NotBlank @Size(max = 500) String reason,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record RenewTemporalAccessRequest(
            @NotNull Instant effectiveFrom,
            @NotNull Instant expiresAt,
            @NotBlank @Size(max = 500) String justification,
            @Size(max = 120) String idempotencyKey
    ) { }

    public record RevokeTemporalAccessRequest(
            @NotBlank @Size(max = 500) String reason,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record CancelTemporalAccessRequest(
            @NotBlank @Size(max = 500) String reason,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record TemporalAccessResponse(
            Long id,
            Long principalId,
            Long requesterId,
            Long tenantId,
            TemporalScopeType scopeType,
            String resourceType,
            String resourceId,
            String organizationUnit,
            TargetType targetType,
            String canonicalIdentifier,
            GrantEffect grantEffect,
            AccessTier accessTier,
            RequestKind requestKind,
            Long parentTemporalId,
            Long linkedAccessRequestId,
            Long linkedRoleAssignmentId,
            Long linkedPermissionGrantId,
            TemporalStatus status,
            Instant effectiveFrom,
            Instant expiresAt,
            String justification,
            String approvalReference,
            Long approverId,
            Instant approvedAt,
            Instant activatedAt,
            Instant revokedAt,
            Long revokedBy,
            String revocationReason,
            Instant expiredAt,
            Instant cancelledAt,
            Instant reminderSentAt,
            long securityRevision,
            long version,
            Instant createdAt,
            Instant updatedAt,
            boolean currentlyEffective
    ) { }

    public record TemporalAccessHistoryResponse(
            Long id,
            Long temporalAccessId,
            Long principalId,
            Long tenantId,
            String eventType,
            String previousStatus,
            String newStatus,
            Long actorId,
            String actorUsername,
            String details,
            long securityRevision,
            String correlationId,
            Instant createdAt
    ) { }

    public record TemporalDecisionResponse(
            Long temporalAccessId,
            boolean allowed,
            String reasonCode,
            String detail,
            Instant evaluatedAtUtc,
            Instant effectiveFromUtc,
            Instant expiresAtUtc,
            long securityRevision,
            List<String> blockers
    ) { }

    public record TemporalAccessDashboardResponse(
            long scheduledCount,
            long activeCount,
            long expiringSoonCount,
            long pendingApprovalCount,
            long expiredCount,
            long revokedCount,
            long activationBlockedCount,
            boolean delegationEnabled,
            List<String> delegationBlockers,
            List<TemporalAccessResponse> expiringSoonItems
    ) { }

    public record LifecycleBatchResult(
            boolean lockAcquired,
            int activated,
            int expired,
            int remindersSent,
            int blockedOnActivation,
            Instant executedAtUtc
    ) { }
}
