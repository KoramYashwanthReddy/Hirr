package com.hyrrapp.common.iam.remediation;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

public final class RemediationModels {
    private RemediationModels() { }

    public enum GovernanceScopeType { PLATFORM, COMPANY }
    public enum RemediationSourceType {
        ACCESS_RISK_M48, CERTIFICATION_M47, JML_M46, SOD_M45, COMPLIANCE_M49, MANUAL
    }
    public enum TargetType { ROLE_ASSIGNMENT, PERMISSION_GRANT, TEMPORAL_ACCESS, PRIVILEGED_SESSION, POLICY_CONTROL }
    public enum SeverityLevel { LOW, MEDIUM, HIGH, CRITICAL }
    public enum RemediationCaseStatus {
        OPEN, PLAN_SUBMITTED, PLAN_APPROVED, EXECUTING, EXECUTED,
        EXECUTION_BLOCKED, VERIFIED_CLOSED, ESCALATED, REOPENED
    }
    public enum ExceptionStatus {
        REQUESTED, APPROVED, ACTIVE, EXPIRED, REVOKED, REJECTED
    }
    public enum RiskAcceptanceStatus {
        PENDING_APPROVAL, ACCEPTED, EXPIRED, REVOKED, REJECTED
    }

    public record CreateRemediationCaseRequest(
            @NotNull RemediationSourceType sourceType,
            @Positive Long sourceRecordId,
            @NotNull @Positive Long principalId,
            @NotNull GovernanceScopeType scopeType,
            @Positive Long tenantId,
            @NotNull TargetType targetType,
            @Positive Long targetRecordId,
            @NotBlank @Size(max = 180) String canonicalIdentifier,
            @NotNull SeverityLevel severity,
            @Positive Long ownerId,
            @NotNull Instant dueAt,
            @Size(max = 120) String idempotencyKey
    ) { }

    public record RemediationCaseActionRequest(
            @NotBlank @Size(max = 500) String notes,
            @Positive Long ownerId,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record RemediationCaseResponse(
            Long id, String caseCode, RemediationSourceType sourceType, Long sourceRecordId,
            Long principalId, Long tenantId, GovernanceScopeType scopeType, TargetType targetType,
            Long targetRecordId, String canonicalIdentifier, SeverityLevel severity,
            Long ownerId, String planSummary, Long planApprovedBy, Instant planApprovedAt,
            Long executedBy, Instant executedAt, Long verifiedBy, Instant verifiedAt,
            Instant dueAt, Instant escalatedAt, RemediationCaseStatus status,
            String residualRiskNotes, int reopenCount, long snapshotSecurityRevision,
            long version, Instant createdAt
    ) { }

    public record RequestExceptionRequest(
            @Positive Long remediationCaseId,
            @NotBlank @Size(max = 120) String policyReference,
            @NotNull @Positive Long principalId,
            @NotNull GovernanceScopeType scopeType,
            @Positive Long tenantId,
            @NotNull TargetType targetType,
            @NotBlank @Size(max = 180) String canonicalIdentifier,
            @NotBlank @Size(max = 180) String resourceScope,
            @NotBlank @Size(max = 500) String businessJustification,
            @NotBlank @Size(max = 500) String compensatingControl,
            @NotBlank @Size(max = 180) String evidenceReference,
            @NotNull SeverityLevel riskLevel,
            @NotNull Instant effectiveFrom,
            @NotNull Instant expiresAt,
            Instant reassessmentDueAt,
            @Size(max = 120) String idempotencyKey
    ) { }

    public record ExceptionDecisionRequest(
            @NotNull Boolean approved,
            @NotBlank @Size(max = 500) String notes,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record RenewExceptionRequest(
            @NotNull Instant newExpiresAt,
            @NotBlank @Size(max = 500) String businessJustification,
            @NotNull @PositiveOrZero Long expectedVersion
    ) { }

    public record GovernanceExceptionResponse(
            Long id, String exceptionCode, Long remediationCaseId, String policyReference,
            Long principalId, Long tenantId, GovernanceScopeType scopeType, TargetType targetType,
            String canonicalIdentifier, String resourceScope, Long requesterId,
            String businessJustification, String compensatingControl, String evidenceReference,
            SeverityLevel riskLevel, ExceptionStatus status, Long approvedBy, Instant approvedAt,
            Long revokedBy, Instant revokedAt, String revocationReason,
            Instant effectiveFrom, Instant expiresAt, Instant reassessmentDueAt,
            int renewalCount, long version, Instant createdAt
    ) { }

    public record RequestRiskAcceptanceRequest(
            @Positive Long remediationCaseId,
            @Positive Long exceptionId,
            @NotNull @Positive Long principalId,
            @NotNull GovernanceScopeType scopeType,
            @Positive Long tenantId,
            @NotNull SeverityLevel residualRiskLevel,
            @NotBlank @Size(max = 500) String businessJustification,
            @NotBlank @Size(max = 500) String compensatingControl,
            @NotNull Instant reviewDueAt,
            @NotNull Instant expiresAt
    ) { }

    public record RiskAcceptanceResponse(
            Long id, String acceptanceCode, Long remediationCaseId, Long exceptionId,
            Long principalId, Long tenantId, GovernanceScopeType scopeType,
            SeverityLevel residualRiskLevel, String businessJustification, String compensatingControl,
            Long requestedBy, Long approvedBy, Instant approvedAt, Instant reviewDueAt,
            Instant expiresAt, RiskAcceptanceStatus status, long version, Instant createdAt
    ) { }

    public record RemediationHistoryResponse(
            Long id, Long remediationCaseId, Long exceptionId, Long riskAcceptanceId,
            Long principalId, Long tenantId, String eventType, String previousStatus,
            String newStatus, Long actorId, String actorUsername, String details, Instant createdAt
    ) { }

    public record RemediationDashboardResponse(
            long openCasesCount,
            long planApprovedCasesCount,
            long executedCasesCount,
            long verifiedClosedCasesCount,
            long escalatedCasesCount,
            long requestedExceptionsCount,
            long activeExceptionsCount,
            long expiredOrRevokedExceptionsCount,
            long acceptedRisksCount,
            boolean delegationEnabled,
            boolean redisEnabled,
            List<String> unresolvedRecoveryBlockers
    ) { }
}
