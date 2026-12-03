package com.hyrrapp.common.iam.risk;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

public final class AccessRiskModels {
    private AccessRiskModels() { }

    public enum RiskCategory {
        EXCESSIVE_PRIVILEGE, UNUSED_PERMISSION, INACTIVE_ACCOUNT, ORPHANED_ASSIGNMENT,
        TERMINATED_MEMBERSHIP, PRIVILEGE_ACCUMULATION, UNNECESSARY_PRIVILEGED, EXPIRED_STALE_AUTHORITY
    }
    public enum RiskSeverity { LOW, MEDIUM, HIGH, CRITICAL }
    public enum RiskScopeType { PLATFORM, COMPANY }
    public enum PolicyStatus { DRAFT, ACTIVE, SUSPENDED }
    public enum ScanMode { SCHEDULED, ON_DEMAND }
    public enum ScanStatus { RUNNING, COMPLETED, FAILED }
    public enum TelemetryStatus { SUFFICIENT, INSUFFICIENT_TELEMETRY, NOT_APPLICABLE }
    public enum FindingStatus {
        SUSPECTED, VERIFIED, INVESTIGATING, REMEDIATION_PENDING,
        REMEDIATION_APPROVED, REMEDIATION_BLOCKED, REMEDIATED, RESOLVED_FALSE_POSITIVE, REOPENED
    }

    public record CreateRiskPolicyRequest(
            @NotBlank @Size(max = 64) String policyCode,
            @NotNull RiskCategory riskCategory,
            @NotNull RiskSeverity severity,
            @NotNull RiskScopeType scopeType,
            @Positive Long tenantId,
            @Min(1) @Max(3650) Integer inactivityDays,
            @Min(1) @Max(100) Integer maxRolesThreshold,
            Boolean excludeServiceAccounts,
            Boolean requireIndependentApproval
    ) { }

    public record RiskPolicyResponse(
            Long id, String policyCode, RiskCategory riskCategory, RiskSeverity severity,
            RiskScopeType scopeType, Long tenantId, Integer inactivityDays, Integer maxRolesThreshold,
            boolean excludeServiceAccounts, boolean requireIndependentApproval,
            boolean autoRemediationEnabled, PolicyStatus status, long version, Instant createdAt
    ) { }

    public record RunScanRequest(
            @NotNull RiskScopeType scopeType,
            @Positive Long tenantId,
            @Size(max = 120) String idempotencyKey
    ) { }

    public record ScanResponse(
            Long id, String scanCode, RiskScopeType scopeType, Long tenantId,
            ScanMode scanMode, ScanStatus status, int findingsDetected,
            int findingsDeduplicated, Instant startedAt, Instant completedAt, String errorMessage
    ) { }

    public record FindingActionRequest(
            @NotBlank @Size(max = 500) String notes,
            @Positive Long assignToUserId,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record FindingResponse(
            Long id, Long scanId, Long policyId, String findingFingerprint,
            RiskCategory riskCategory, RiskSeverity severity, Long principalId, Long tenantId,
            String targetType, Long sourceRecordId, String canonicalIdentifier,
            TelemetryStatus telemetryStatus, String evidenceJson, String recommendedAction,
            FindingStatus status, Long assignedToId, Long approvedBy, Instant approvedAt,
            Long remediatedBy, Instant remediatedAt, Long verifiedBy, Instant verifiedAt,
            String resolutionNotes, long snapshotSecurityRevision, long version, Instant createdAt
    ) { }

    public record RiskHistoryResponse(
            Long id, Long findingId, Long scanId, Long principalId, Long tenantId,
            String eventType, String previousStatus, String newStatus, Long actorId,
            String actorUsername, String details, long securityRevision, Instant createdAt
    ) { }

    public record RiskDashboardResponse(
            long activePoliciesCount,
            long suspectedCount,
            long verifiedCount,
            long remediationApprovedCount,
            long remediationBlockedCount,
            long remediatedCount,
            long criticalOrHighOpenCount,
            long insufficientTelemetryCount,
            boolean delegationEnabled,
            List<String> delegationBlockers
    ) { }
}
