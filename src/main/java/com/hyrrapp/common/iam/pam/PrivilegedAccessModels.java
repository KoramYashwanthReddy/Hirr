package com.hyrrapp.common.iam.pam;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

public final class PrivilegedAccessModels {
    private PrivilegedAccessModels() { }

    public enum PamScopeType { PLATFORM, COMPANY, RESOURCE }
    public enum PamTargetType { ROLE, PERMISSION }
    public enum AllowedMode { JIT_ELEVATION, BREAK_GLASS, BOTH }
    public enum EligibilityStatus { ACTIVE, SUSPENDED, REVOKED, EXPIRED }
    public enum AccessMode { JIT_ELEVATION, BREAK_GLASS }
    public enum PamSessionStatus {
        PENDING_APPROVAL, APPROVED_AWAITING_STEP_UP, ACTIVATION_BLOCKED,
        ACTIVE, EXPIRED, REVOKED, REJECTED, CANCELLED
    }
    public enum ReviewStatus {
        NOT_REQUIRED, PENDING_REVIEW, UNDER_INVESTIGATION, REVIEWED_APPROVED, REVIEWED_FLAGGED
    }
    public enum ApprovalDecision { APPROVE, REJECT }

    public record CreateEligibilityRequest(
            @NotNull @Positive Long principalId,
            @NotNull PamScopeType scopeType,
            @Positive Long tenantId,
            @Size(max = 64) String resourceType,
            @Size(max = 120) String resourceId,
            @NotNull PamTargetType targetType,
            @NotBlank @Size(max = 180) String canonicalIdentifier,
            @NotNull AllowedMode allowedMode,
            @NotNull @Min(1) @Max(240) Integer maxDurationMinutes,
            Boolean requiresStepUp,
            @Min(2) @Max(5) Integer requiredApprovers,
            Boolean requiresSecurityGovernance,
            @NotNull Instant validFrom,
            Instant validUntil,
            @NotBlank @Size(max = 160) String approvalReference,
            @NotBlank @Size(max = 500) String justification
    ) { }

    public record EligibilityResponse(
            Long id,
            Long principalId,
            Long tenantId,
            PamScopeType scopeType,
            String resourceType,
            String resourceId,
            PamTargetType targetType,
            String canonicalIdentifier,
            AllowedMode allowedMode,
            int maxDurationMinutes,
            boolean requiresStepUp,
            int requiredApprovers,
            boolean requiresSecurityGovernance,
            EligibilityStatus status,
            Instant validFrom,
            Instant validUntil,
            Long grantedBy,
            String approvalReference,
            String justification,
            long version,
            Instant createdAt
    ) { }

    public record CreatePrivilegedSessionRequest(
            @NotNull @Positive Long eligibilityId,
            @NotNull AccessMode accessMode,
            @NotNull @Min(1) @Max(240) Integer requestedDurationMinutes,
            @NotBlank @Size(max = 500) String justification,
            @Size(max = 120) String incidentReference,
            @Size(max = 120) String idempotencyKey
    ) { }

    public record ApprovalDecisionRequest(
            @NotNull ApprovalDecision decision,
            @NotBlank @Size(max = 500) String justification,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record ActivatePrivilegedSessionRequest(
            @NotBlank @Size(max = 64) String stepUpToken,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record RevokePrivilegedSessionRequest(
            @NotBlank @Size(max = 500) String reason,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record EmergencyReviewRequest(
            @NotNull ReviewStatus reviewStatus,
            @NotBlank @Size(max = 1000) String findings,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record PrivilegedApprovalResponse(
            Long id,
            Long sessionId,
            Long approverId,
            String approverRole,
            boolean securityGovernance,
            ApprovalDecision decision,
            String justification,
            Instant decidedAt
    ) { }

    public record PrivilegedSessionResponse(
            Long id,
            Long eligibilityId,
            Long principalId,
            Long requesterId,
            Long issuerId,
            Long tenantId,
            PamScopeType scopeType,
            String resourceType,
            String resourceId,
            PamTargetType targetType,
            String canonicalIdentifier,
            AccessMode accessMode,
            PamSessionStatus status,
            int requestedDurationMinutes,
            Instant effectiveFrom,
            Instant expiresAt,
            long remainingSeconds,
            String justification,
            String incidentReference,
            String intentDigest,
            int requiredApprovals,
            int receivedApprovals,
            boolean securityGovernanceApproved,
            Instant stepUpVerifiedAt,
            Instant activatedAt,
            Instant revokedAt,
            Long revokedBy,
            String revocationReason,
            Instant expiredAt,
            ReviewStatus reviewStatus,
            Long reviewedBy,
            Instant reviewedAt,
            String reviewFindings,
            long securityRevision,
            long version,
            Instant createdAt,
            List<PrivilegedApprovalResponse> approvals
    ) { }

    public record PrivilegedActivityHistoryResponse(
            Long id,
            Long sessionId,
            Long eligibilityId,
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

    public record PrivilegedDecisionResponse(
            Long sessionId,
            boolean allowed,
            String reasonCode,
            String detail,
            Instant evaluatedAtUtc,
            Instant effectiveFromUtc,
            Instant expiresAtUtc,
            long securityRevision,
            List<String> blockers
    ) { }

    public record PrivilegedDashboardResponse(
            long activeEligibilitiesCount,
            long pendingApprovalCount,
            long awaitingStepUpCount,
            long activeSessionsCount,
            long activationBlockedCount,
            long breakGlassActiveCount,
            long pendingEmergencyReviewsCount,
            long revokedCount,
            long expiredCount,
            boolean delegationEnabled,
            List<String> delegationBlockers
    ) { }
}
