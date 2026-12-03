package com.hyrrapp.common.iam.certification;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

public final class CertificationModels {
    private CertificationModels() { }

    public enum CampaignType { PERIODIC, IDENTITY, ROLE, PERMISSION, PRIVILEGED_ACCESS, ORGANIZATIONAL }
    public enum CertScopeType { PLATFORM, COMPANY, DEPARTMENT, WORKSPACE }
    public enum CampaignStatus { DRAFT, SCHEDULED, ACTIVE, OVERDUE, COMPLETED_PENDING_REMEDIATION, COMPLETED, CANCELLED }
    public enum OverduePolicy { ESCALATE, REVOKE_FAIL_CLOSED, BLOCK_RETENTION }
    public enum CertItemType { ROLE_ASSIGNMENT, DIRECT_PERMISSION, INHERITED_PERMISSION, TEMPORAL_ACCESS, PRIVILEGED_ACCESS }
    public enum ReviewDecision { UNREVIEWED, RETAIN, REVOKE, ESCALATE }
    public enum RemediationStatus { NONE, PENDING, REMEDIATED, REMEDIATION_BLOCKED, DRIFT_DETECTED }

    public record CreateCampaignRequest(
            @NotBlank @Size(max = 64) String campaignCode,
            @NotBlank @Size(max = 200) String title,
            @NotNull CampaignType campaignType,
            @NotNull CertScopeType scopeType,
            @Positive Long tenantId,
            @Size(max = 120) String department,
            @Size(max = 120) String workspace,
            @NotNull Instant scheduledStartAt,
            @NotNull Instant dueAt,
            OverduePolicy overduePolicy,
            @Size(max = 120) String idempotencyKey
    ) { }

    public record LaunchCampaignRequest(
            @NotNull @Positive Long defaultReviewerId,
            @Positive Long targetPrincipalId,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record ItemDecisionRequest(
            @NotNull ReviewDecision decision,
            @NotBlank @Size(max = 500) String justification,
            @Positive Long escalateToReviewerId,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record BulkDecisionEntry(
            @NotNull @Positive Long itemId,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record BulkDecisionRequest(
            @NotEmpty List<BulkDecisionEntry> items,
            @NotNull ReviewDecision decision,
            @NotBlank @Size(max = 500) String justification,
            @Positive Long escalateToReviewerId
    ) { }

    public record CampaignResponse(
            Long id, String campaignCode, String title, CampaignType campaignType,
            CertScopeType scopeType, Long tenantId, String department, String workspace,
            CampaignStatus status, Instant scheduledStartAt, Instant dueAt, Instant completedAt,
            OverduePolicy overduePolicy, Long createdBy, long totalItems, long unreviewedItems,
            long pendingRemediationItems, long securityRevision, long version, Instant createdAt
    ) { }

    public record CertificationItemResponse(
            Long id, Long campaignId, Long principalId, Long reviewerId, Long escalatedToId,
            Long tenantId, CertItemType itemType, Long sourceRecordId, String canonicalIdentifier,
            boolean inherited, String inheritedFromRole, boolean protectedPermission, boolean privileged,
            String snapshotDigest, Instant snapshotCapturedAt, ReviewDecision decision,
            String decisionJustification, Long decidedBy, Instant decidedAt,
            RemediationStatus remediationStatus, String remediationNotes, Instant remediatedAt,
            Instant overdueProcessedAt, long version
    ) { }

    public record CertificationHistoryResponse(
            Long id, Long campaignId, Long itemId, Long principalId, Long tenantId,
            String eventType, String previousStatus, String newStatus, Long actorId,
            String actorUsername, String details, long securityRevision, Instant createdAt
    ) { }

    public record CertificationDashboardResponse(
            long activeCampaignsCount,
            long scheduledCampaignsCount,
            long overdueCampaignsCount,
            long completedPendingRemediationCount,
            long completedCampaignsCount,
            long unreviewedItemsCount,
            long pendingRemediationCount,
            long driftDetectedCount,
            boolean delegationEnabled,
            List<String> delegationBlockers
    ) { }
}
