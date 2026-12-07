package com.hyrrapp.common.iam.company;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

import static com.hyrrapp.common.iam.company.IamCompanyModels.*;

@Service
@RequiredArgsConstructor
public class IamCompanyAccessService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final IamCompanySecurityService securityService;
    private final CompanyMemberRepository companyMemberRepository;
    private final IamM54CompanyCustomRoleRepository customRoleRepository;
    private final IamM54OrgUnitRepository orgUnitRepository;
    private final IamM54CompanyGovernanceRequestRepository requestRepository;
    private final IamM54AuditHistoryRepository auditHistoryRepository;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public List<AuthorizedCompanySummary> listAuthorizedCompanies(UserPrincipal actor) {
        if (actor == null || actor.getId() == null) {
            throw new AccessDeniedException("Authentication required");
        }
        return companyMemberRepository.findByUserId(actor.getId()).stream()
                .filter(m -> m.getCompany() != null)
                .map(m -> new AuthorizedCompanySummary(
                        m.getCompany().getId(),
                        m.getCompany().getName(),
                        m.getRole() != null ? m.getRole().name() : "UNKNOWN",
                        m.getStatus() != null ? m.getStatus().name() : "UNKNOWN"
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public CompanyAccessDashboard getDashboard(Long tenantId, UserPrincipal actor) {
        securityService.requireCompanyRead(tenantId, actor);

        List<CompanyMember> members = companyMemberRepository.findByCompanyId(tenantId);
        String companyName = members.stream()
                .map(m -> m.getCompany() != null ? m.getCompany().getName() : null)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("Company #" + tenantId);

        long active = members.stream().filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).count();
        long suspended = members.stream().filter(m -> m.getStatus() == CompanyMemberStatus.SUSPENDED).count();
        Map<String, Long> roleDist = new TreeMap<>();
        for (CompanyMember m : members) {
            String role = m.getRole() != null ? m.getRole().name() : "UNKNOWN";
            roleDist.merge(role, 1L, Long::sum);
        }

        long pendingInvites = safeCount("SELECT COUNT(*) FROM company_invitations WHERE company_id = ? AND status = 'PENDING'", tenantId);
        long customRoles = customRoleRepository.findByTenantIdOrderByIdAsc(tenantId).size();
        long orgUnits = orgUnitRepository.findByTenantIdOrderByIdAsc(tenantId).size();
        long pendingReqs = requestRepository.countByTenantIdAndStatus(tenantId, CompanyRequestStatus.PENDING_APPROVAL);
        long openRisks = safeCount("SELECT COUNT(*) FROM iam_access_risk_findings WHERE tenant_id = ? AND status IN ('OPEN', 'ACKNOWLEDGED', 'IN_REMEDIATION')", tenantId);

        List<CompanyAuditItem> activity = auditHistoryRepository.findTop15ByTenantIdOrderByOccurredAtDescIdDesc(tenantId)
                .stream()
                .map(a -> new CompanyAuditItem(
                        a.getEventCode(),
                        securityService.maskActorId(a.getActorId()),
                        a.getActorRole(),
                        a.getActionType(),
                        a.getTargetType(),
                        a.getTargetId(),
                        a.getOutcome(),
                        a.getReason(),
                        a.getOccurredAt()
                ))
                .toList();

        return new CompanyAccessDashboard(
                tenantId,
                companyName,
                securityService.isReadOnly(actor),
                true,
                members.size(),
                active,
                suspended,
                pendingInvites,
                customRoles,
                orgUnits,
                pendingReqs,
                openRisks,
                roleDist,
                List.of(
                        "Company permission ceiling: protected platform permissions (iam.boundary.*, Sensitivity.PROTECTED) are prohibited.",
                        "Organization unit membership never implicitly grants permissions across unrelated departments or teams.",
                        "Custom role activation and ownership transfer execution remain fail-closed until IAM-R1..IAM-R6 close."
                ),
                activity
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<CompanyMemberItem> listMembers(
            Long tenantId,
            String search,
            CompanyMemberStatus status,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireCompanyRead(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        String needle = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<CompanyMemberItem> items = companyMemberRepository.findByCompanyId(tenantId).stream()
                .filter(m -> status == null || m.getStatus() == status)
                .map(m -> {
                    var u = m.getUser();
                    String name = u != null && u.getName() != null ? u.getName() : "Member #" + (u != null ? u.getId() : m.getId());
                    String email = securityService.maskEmail(u != null ? u.getEmail() : null);
                    return new CompanyMemberItem(
                            m.getId(),
                            u != null ? u.getId() : null,
                            name,
                            email,
                            m.getRole() != null ? m.getRole().name() : "UNKNOWN",
                            m.getStatus() != null ? m.getStatus().name() : "UNKNOWN",
                            u != null ? u.getDepartment() : null,
                            null
                    );
                })
                .filter(item -> needle.isEmpty()
                        || item.displayName().toLowerCase(Locale.ROOT).contains(needle)
                        || item.maskedEmail().toLowerCase(Locale.ROOT).contains(needle)
                        || item.companyRole().toLowerCase(Locale.ROOT).contains(needle))
                .toList();

        int from = Math.min(safePage * safeSize, items.size());
        int to = Math.min(from + safeSize, items.size());
        int totalPages = (int) Math.ceil((double) items.size() / safeSize);

        return PageResponse.<CompanyMemberItem>builder()
                .content(items.subList(from, to))
                .page(safePage)
                .size(safeSize)
                .totalElements(items.size())
                .totalPages(totalPages)
                .first(safePage == 0)
                .last(safePage + 1 >= totalPages)
                .build();
    }

    @Transactional
    public CompanyGovernanceRequestItem submitMembershipLifecycleRequest(
            Long tenantId,
            MembershipLifecyclePayload payload,
            UserPrincipal actor
    ) {
        securityService.revalidateForCompanyMutation(tenantId, actor, false);
        if (payload.requestKind() != CompanyRequestKind.MEMBERSHIP_SUSPEND
                && payload.requestKind() != CompanyRequestKind.MEMBERSHIP_REVOKE) {
            throw new BadRequestException("Invalid membership lifecycle request kind");
        }
        if (Objects.equals(payload.targetPrincipalId(), actor.getId())) {
            throw new AccessDeniedException("Self-suspension or self-revocation is prohibited");
        }
        companyMemberRepository.findByCompanyIdAndUserId(tenantId, payload.targetPrincipalId())
                .orElseThrow(() -> new BadRequestException("Target principal is not a member of company " + tenantId));

        IamM54CompanyGovernanceRequestEntity saved = requestRepository.save(
                IamM54CompanyGovernanceRequestEntity.builder()
                        .requestCode("IAM-M54-MEM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .tenantId(tenantId)
                        .requestKind(payload.requestKind())
                        .targetIdentifier("PRINCIPAL:" + payload.targetPrincipalId())
                        .payloadJson(toJson(payload))
                        .impactSummary(payload.requestKind() + " for member " + payload.targetPrincipalId())
                        .justification(payload.justification())
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .executionState("NOT_EXECUTED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(CompanyRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(payload.correlationId())
                        .build()
        );

        securityService.recordAudit(actor, tenantId, payload.requestKind().name() + "_REQUESTED", "COMPANY_MEMBER", String.valueOf(payload.targetPrincipalId()), "SUCCESS", payload.justification(), payload.correlationId());
        return toResponse(saved);
    }

    @Transactional
    public CompanyGovernanceRequestItem submitOwnershipTransferRequest(
            Long tenantId,
            OwnershipTransferPayload payload,
            UserPrincipal actor
    ) {
        securityService.revalidateForCompanyMutation(tenantId, actor, true);
        if (Objects.equals(payload.proposedOwnerPrincipalId(), actor.getId())) {
            throw new BadRequestException("Proposed owner must be distinct from current owner");
        }
        companyMemberRepository.findByCompanyIdAndUserId(tenantId, payload.proposedOwnerPrincipalId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new BadRequestException("Proposed owner must be an active member of company " + tenantId));

        IamM54CompanyGovernanceRequestEntity saved = requestRepository.save(
                IamM54CompanyGovernanceRequestEntity.builder()
                        .requestCode("IAM-M54-OWN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .tenantId(tenantId)
                        .requestKind(CompanyRequestKind.OWNERSHIP_TRANSFER)
                        .targetIdentifier("NEW_OWNER:" + payload.proposedOwnerPrincipalId())
                        .payloadJson(toJson(payload))
                        .impactSummary("Governed company ownership transfer to principal " + payload.proposedOwnerPrincipalId())
                        .justification(payload.justification())
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .executionState("NOT_EXECUTED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(CompanyRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(payload.correlationId())
                        .build()
        );

        securityService.recordAudit(actor, tenantId, "OWNERSHIP_TRANSFER_REQUESTED", "COMPANY", String.valueOf(tenantId), "SUCCESS", payload.justification(), payload.correlationId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<CompanyGovernanceRequestItem> listGovernanceRequests(
            Long tenantId,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireCompanyRead(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        var res = requestRepository.findByTenantIdOrderByRequestedAtDescIdDesc(tenantId, PageRequest.of(safePage, safeSize));
        return PageResponse.<CompanyGovernanceRequestItem>builder()
                .content(res.getContent().stream().map(IamCompanyAccessService::toResponse).toList())
                .page(res.getNumber())
                .size(res.getSize())
                .totalElements(res.getTotalElements())
                .totalPages(res.getTotalPages())
                .first(res.isFirst())
                .last(res.isLast())
                .build();
    }

    @Transactional
    public CompanyGovernanceRequestItem decideGovernanceRequest(
            Long tenantId,
            long requestId,
            CompanyDecisionPayload payload,
            UserPrincipal actor
    ) {
        securityService.revalidateForCompanyMutation(tenantId, actor, false);
        IamM54CompanyGovernanceRequestEntity entity = requestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Company governance request not found: " + requestId));
        if (!Objects.equals(entity.getTenantId(), tenantId)) {
            throw new AccessDeniedException("Cross-company governance request access denied");
        }
        if (entity.getVersion() != payload.expectedVersion()) {
            throw new BadRequestException("Stale governance request version");
        }
        if (entity.getStatus() != CompanyRequestStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Governance request is no longer pending approval");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId())) {
            throw new AccessDeniedException("Self-approval of company governance request is prohibited");
        }

        entity.setApproverId(actor.getId());
        entity.setDecisionReason(payload.reason());
        entity.setApprovedAt(Instant.now());
        if (payload.approve()) {
            entity.setApprovedState("APPROVED");
            entity.setStatus(CompanyRequestStatus.APPROVED);
        } else {
            entity.setApprovedState("REJECTED");
            entity.setStatus(CompanyRequestStatus.REJECTED);
        }
        IamM54CompanyGovernanceRequestEntity saved = requestRepository.save(entity);
        securityService.recordAudit(actor, tenantId, payload.approve() ? "REQUEST_APPROVED" : "REQUEST_REJECTED", "COMPANY_REQUEST", entity.getRequestCode(), "SUCCESS", payload.reason(), payload.correlationId());
        return toResponse(saved);
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public CompanyGovernanceRequestItem executeGovernanceRequest(
            Long tenantId,
            long requestId,
            CompanyExecutePayload payload,
            UserPrincipal actor
    ) {
        securityService.revalidateForCompanyMutation(tenantId, actor, false);
        IamM54CompanyGovernanceRequestEntity entity = requestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Company governance request not found: " + requestId));
        if (!Objects.equals(entity.getTenantId(), tenantId)) {
            throw new AccessDeniedException("Cross-company governance request access denied");
        }
        if (entity.getVersion() != payload.expectedVersion()) {
            throw new BadRequestException("Stale governance request version");
        }
        if (entity.getStatus() != CompanyRequestStatus.APPROVED) {
            throw new BadRequestException("Governance request must be approved before execution");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId()) || Objects.equals(entity.getApproverId(), actor.getId())) {
            throw new AccessDeniedException("Execution requires an operator distinct from requester and approver");
        }

        // Fail closed under IAM-R1..IAM-R6 / CustomRoleGovernanceService NO-GO
        entity.setExecutorId(actor.getId());
        entity.setExecutedAt(Instant.now());
        entity.setExecutionState("EXECUTION_BLOCKED");
        entity.setEffectiveState("NOT_EFFECTIVE");
        entity.setStatus(CompanyRequestStatus.EXECUTION_BLOCKED);
        entity.setExecutionBlockerReason("NO-GO: Company authority activation remains blocked until IAM-R1..IAM-R6 close.");
        requestRepository.save(entity);

        securityService.recordAudit(actor, tenantId, "REQUEST_EXECUTION_BLOCKED", "COMPANY_REQUEST", entity.getRequestCode(), "BLOCKED", entity.getExecutionBlockerReason(), payload.correlationId());
        throw new AccessDeniedException(entity.getExecutionBlockerReason());
    }

    private long safeCount(String sql, Object... args) {
        try {
            Long val = jdbcTemplate.queryForObject(sql, Long.class, args);
            return val != null ? val : 0L;
        } catch (Exception ex) {
            return 0L;
        }
    }

    public static CompanyGovernanceRequestItem toResponse(IamM54CompanyGovernanceRequestEntity e) {
        return new CompanyGovernanceRequestItem(
                e.getId(),
                e.getRequestCode(),
                e.getTenantId(),
                e.getRequestKind(),
                e.getTargetIdentifier(),
                e.getImpactSummary(),
                e.getJustification(),
                e.getRequestedState(),
                e.getApprovedState(),
                e.getExecutionState(),
                e.getEffectiveState(),
                e.getStatus(),
                e.getRequesterId(),
                e.getApproverId(),
                e.getExecutorId(),
                e.getDecisionReason(),
                e.getExecutionBlockerReason(),
                e.getCorrelationId(),
                e.getRequestedAt(),
                e.getApprovedAt(),
                e.getExecutedAt(),
                e.getVersion()
        );
    }

    private String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
