package com.hyrrapp.common.iam.company;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class IamCompanyModels {
    private IamCompanyModels() {
    }

    public enum OrgUnitType {
        DEPARTMENT,
        TEAM,
        BRANCH,
        WORKSPACE
    }

    public enum CompanyRequestKind {
        CUSTOM_ROLE_CREATE,
        CUSTOM_ROLE_CLONE,
        CUSTOM_ROLE_UPDATE,
        CUSTOM_ROLE_RETIRE,
        MEMBERSHIP_SUSPEND,
        MEMBERSHIP_REVOKE,
        OWNERSHIP_TRANSFER,
        ORG_RESTRUCTURE
    }

    public enum CompanyRequestStatus {
        PENDING_APPROVAL,
        APPROVED,
        EXECUTED,
        EXECUTION_BLOCKED,
        REJECTED,
        CANCELLED
    }

    public record AuthorizedCompanySummary(
            Long tenantId,
            String companyName,
            String memberRole,
            String memberStatus
    ) {
    }

    public record CompanyAccessDashboard(
            Long tenantId,
            String companyName,
            boolean readOnlyActor,
            boolean customRolesBlockedByNoGo,
            long totalMembers,
            long activeMembers,
            long suspendedMembers,
            long pendingInvitations,
            long customRolesCount,
            long orgUnitsCount,
            long pendingGovernanceRequests,
            long openRisksCount,
            Map<String, Long> roleDistribution,
            List<String> permissionCeilingNotes,
            List<CompanyAuditItem> recentActivity
    ) {
    }

    public record CompanyMemberItem(
            Long memberId,
            Long principalId,
            String displayName,
            String maskedEmail,
            String companyRole,
            String status,
            String department,
            Instant joinedAt
    ) {
    }

    public record CompanyCustomRoleItem(
            Long id,
            Long tenantId,
            String roleCode,
            String name,
            String classification,
            String description,
            List<String> permissionKeys,
            String sourceRoleCode,
            String status,
            String originKind,
            boolean protectedRole,
            long version
    ) {
    }

    public record OrgUnitItem(
            Long id,
            Long tenantId,
            Long parentUnitId,
            OrgUnitType unitType,
            String unitCode,
            String name,
            String description,
            String status,
            long memberCount,
            long version
    ) {
    }

    public record OrgUnitMemberItem(
            Long id,
            Long orgUnitId,
            Long principalId,
            String displayName,
            String maskedEmail,
            String orgRole,
            String status
    ) {
    }

    public record OrgComparisonResponse(
            Long leftUnitId,
            Long rightUnitId,
            List<Long> sharedPrincipalIds,
            List<Long> onlyLeftPrincipalIds,
            List<Long> onlyRightPrincipalIds
    ) {
    }

    public record CompanyGovernanceRequestItem(
            Long id,
            String requestCode,
            Long tenantId,
            CompanyRequestKind requestKind,
            String targetIdentifier,
            String impactSummary,
            String justification,
            String requestedState,
            String approvedState,
            String executionState,
            String effectiveState,
            CompanyRequestStatus status,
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

    public record CompanyAuditItem(
            String eventCode,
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

    public record CustomRoleRequestPayload(
            @NotBlank @Size(max = 80) String roleCode,
            @NotBlank @Size(max = 160) String name,
            @NotBlank @Size(max = 64) String classification,
            @NotBlank @Size(max = 1000) String description,
            List<String> permissionKeys,
            String sourceRoleCode,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record MembershipLifecyclePayload(
            @NotNull @Positive Long targetPrincipalId,
            @NotNull CompanyRequestKind requestKind,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record OwnershipTransferPayload(
            @NotNull @Positive Long proposedOwnerPrincipalId,
            @NotBlank @Size(max = 500) String justification,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record CreateOrgUnitPayload(
            Long parentUnitId,
            @NotNull OrgUnitType unitType,
            @NotBlank @Size(max = 64) String unitCode,
            @NotBlank @Size(max = 160) String name,
            @Size(max = 500) String description,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record AssignOrgMemberPayload(
            @NotNull @Positive Long principalId,
            @NotBlank @Size(max = 64) String orgRole,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record TransferOrgMemberPayload(
            @NotNull @Positive Long principalId,
            @NotNull @Positive Long fromUnitId,
            @NotNull @Positive Long toUnitId,
            @NotBlank @Size(max = 64) String orgRole,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record CompanyDecisionPayload(
            long expectedVersion,
            boolean approve,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }

    public record CompanyExecutePayload(
            long expectedVersion,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(max = 120) String correlationId
    ) {
    }
}
