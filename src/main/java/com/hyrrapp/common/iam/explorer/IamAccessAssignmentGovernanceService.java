package com.hyrrapp.common.iam.explorer;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.matrix.IamPermissionCatalogService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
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

import static com.hyrrapp.common.iam.explorer.IamExplorerModels.*;

@Service
@RequiredArgsConstructor
public class IamAccessAssignmentGovernanceService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final IamAdminSecurityService securityService;
    private final IamPermissionCatalogService catalogService;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final IamM53AssignmentRequestRepository requestRepository;
    private final IamM53AuditHistoryRepository auditRepository;
    private final EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public AssignmentImpactPreview previewImpact(CreateAssignmentRequest req, UserPrincipal actor) {
        securityService.requireReadAccess(req.tenantId(), actor);
        boolean selfAssign = Objects.equals(req.targetPrincipalId(), actor.getId());
        boolean protectedTarget = isProtectedTarget(req.targetRoleOrPermission());
        boolean membershipValid = validateMembership(req.targetPrincipalId(), req.tenantId(), req.scopeType());
        List<String> sodWarnings = loadSodWarnings(req.targetRoleOrPermission());
        List<String> blockers = new ArrayList<>();
        if (selfAssign) blockers.add("Self-assignment is prohibited.");
        if (protectedTarget) blockers.add("Protected role or permission assignment is restricted.");
        if (!membershipValid) blockers.add("Target principal lacks active membership in the requested company tenant.");
        blockers.add("Provisioning/activation remains gated by IAM-R1..IAM-R6 NO-GO controls.");

        return new AssignmentImpactPreview(
                req.targetPrincipalId(),
                req.targetRoleOrPermission(),
                protectedTarget,
                selfAssign,
                membershipValid,
                "NO_GO_FAIL_CLOSED",
                sodWarnings,
                blockers
        );
    }

    @Transactional
    public AssignmentRequestResponse submitAssignmentRequest(CreateAssignmentRequest req, UserPrincipal actor) {
        securityService.revalidateForMutation(req.tenantId(), actor);
        User target = userRepository.findById(req.targetPrincipalId())
                .orElseThrow(() -> new BadRequestException("Target principal not found: " + req.targetPrincipalId()));
        if (!target.isActive() || target.isDeleted()) {
            throw new BadRequestException("Target principal is inactive or deleted");
        }
        if (Objects.equals(req.targetPrincipalId(), actor.getId())) {
            throw new AccessDeniedException("Self-assignment is prohibited");
        }
        if (isProtectedTarget(req.targetRoleOrPermission()) && req.requestKind() != AssignmentRequestKind.REVOCATION) {
            throw new AccessDeniedException("Protected role or permission assignment is prohibited");
        }
        if (!validateMembership(req.targetPrincipalId(), req.tenantId(), req.scopeType())) {
            throw new AccessDeniedException("Target principal is not an active member of the requested tenant");
        }
        if (req.expiresAt() != null && !req.expiresAt().isAfter(Instant.now())) {
            throw new BadRequestException("Temporary assignment expiration must be in the future");
        }

        List<String> sodWarnings = loadSodWarnings(req.targetRoleOrPermission());
        IamM53AssignmentRequestEntity saved = requestRepository.save(
                IamM53AssignmentRequestEntity.builder()
                        .requestCode("IAM-M53-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .requestKind(req.requestKind())
                        .targetPrincipalId(req.targetPrincipalId())
                        .tenantId(req.tenantId())
                        .scopeType(req.tenantId() == null ? "PLATFORM" : "COMPANY")
                        .resourceScope(req.resourceScope())
                        .targetRoleOrPermission(req.targetRoleOrPermission())
                        .payloadJson(toJson(req))
                        .impactSummary(req.requestKind() + " for principal " + req.targetPrincipalId() + " -> " + req.targetRoleOrPermission())
                        .sodWarningsJson(toJson(sodWarnings))
                        .grantBoundaryStatus("UNVERIFIED_NO_GO")
                        .justification(req.justification())
                        .expiresAt(req.expiresAt())
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .provisioningState("NOT_PROVISIONED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(AssignmentRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(req.correlationId())
                        .build()
        );

        recordAudit(actor, req.tenantId(), "ASSIGNMENT_REQUESTED", "PRINCIPAL", String.valueOf(req.targetPrincipalId()), "SUCCESS", req.justification(), req.correlationId());
        return toResponse(saved);
    }

    @Transactional
    public List<AssignmentRequestResponse> submitBulkAssignmentRequests(BulkAssignmentRequest bulk, UserPrincipal actor) {
        List<AssignmentRequestResponse> results = new ArrayList<>();
        for (CreateAssignmentRequest item : bulk.items()) {
            results.add(submitAssignmentRequest(item, actor));
        }
        return results;
    }

    @Transactional
    public AssignmentRequestResponse decideRequest(long requestId, AssignmentDecisionRequest req, UserPrincipal actor) {
        IamM53AssignmentRequestEntity entity = requestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Assignment request not found: " + requestId));
        securityService.revalidateForMutation(entity.getTenantId(), actor);

        if (entity.getVersion() != req.expectedVersion()) {
            throw new BadRequestException("Stale assignment request version");
        }
        if (entity.getStatus() != AssignmentRequestStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Assignment request is no longer pending approval");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId()) || Objects.equals(entity.getTargetPrincipalId(), actor.getId())) {
            throw new AccessDeniedException("Self-approval or approving own assignment is prohibited");
        }

        entity.setApproverId(actor.getId());
        entity.setDecisionReason(req.reason());
        entity.setApprovedAt(Instant.now());
        if (req.approve()) {
            entity.setApprovedState("APPROVED");
            entity.setStatus(AssignmentRequestStatus.APPROVED);
        } else {
            entity.setApprovedState("REJECTED");
            entity.setStatus(AssignmentRequestStatus.REJECTED);
        }
        IamM53AssignmentRequestEntity saved = requestRepository.save(entity);
        recordAudit(actor, entity.getTenantId(), req.approve() ? "ASSIGNMENT_APPROVED" : "ASSIGNMENT_REJECTED", "ASSIGNMENT_REQUEST", entity.getRequestCode(), "SUCCESS", req.reason(), req.correlationId());
        return toResponse(saved);
    }

    @Transactional
    public AssignmentRequestResponse executeRequest(long requestId, AssignmentExecuteRequest req, UserPrincipal actor) {
        IamM53AssignmentRequestEntity entity = requestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Assignment request not found: " + requestId));
        securityService.revalidateForMutation(entity.getTenantId(), actor);

        if (entity.getVersion() != req.expectedVersion()) {
            throw new BadRequestException("Stale assignment request version");
        }
        if (entity.getStatus() != AssignmentRequestStatus.APPROVED) {
            throw new BadRequestException("Assignment request must be independently approved before provisioning");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId()) || Objects.equals(entity.getApproverId(), actor.getId())) {
            throw new AccessDeniedException("Provisioning requires an operator distinct from requester and approver");
        }

        // Preserve IAM-R1..IAM-R6 NO-GO gate: provisioning remains fail-closed.
        entity.setExecutorId(actor.getId());
        entity.setExecutedAt(Instant.now());
        entity.setProvisioningState("PROVISIONING_BLOCKED");
        entity.setEffectiveState("NOT_EFFECTIVE");
        entity.setStatus(AssignmentRequestStatus.PROVISIONING_BLOCKED);
        entity.setExecutionBlockerReason("NO-GO: Canonical assignment provisioning remains blocked until IAM-R1..IAM-R6 close.");
        requestRepository.save(entity);

        recordAudit(actor, entity.getTenantId(), "ASSIGNMENT_PROVISIONING_BLOCKED", "ASSIGNMENT_REQUEST", entity.getRequestCode(), "BLOCKED", entity.getExecutionBlockerReason(), req.correlationId());
        throw new AccessDeniedException(entity.getExecutionBlockerReason());
    }

    @Transactional(readOnly = true)
    public PageResponse<AssignmentRequestResponse> listRequests(
            Long tenantId,
            Long principalId,
            AssignmentRequestStatus status,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        var res = requestRepository.findFiltered(tenantId, principalId, status, PageRequest.of(safePage, safeSize));
        return PageResponse.<AssignmentRequestResponse>builder()
                .content(res.getContent().stream().map(IamAccessAssignmentGovernanceService::toResponse).toList())
                .page(res.getNumber())
                .size(res.getSize())
                .totalElements(res.getTotalElements())
                .totalPages(res.getTotalPages())
                .first(res.isFirst())
                .last(res.isLast())
                .build();
    }

    private boolean isProtectedTarget(String target) {
        if (target == null) return true;
        String code = target.contains(":") ? target.substring(target.indexOf(':') + 1) : target;
        return securityService.isReservedRoleCode(code) || catalogService.isProtectedPermissionKey(target);
    }

    private boolean validateMembership(Long principalId, Long tenantId, String scopeType) {
        if (tenantId == null || "PLATFORM".equalsIgnoreCase(scopeType)) {
            return true;
        }
        try {
            return companyMemberRepository.findByCompanyIdAndUserId(tenantId, principalId)
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .isPresent();
        } catch (Exception ex) {
            return false;
        }
    }

    private List<String> loadSodWarnings(String target) {
        try {
            return jdbcTemplate.queryForList(
                    "SELECT rule_code FROM iam_sod_rules WHERE active = TRUE AND (primary_subject = ? OR conflicting_subject = ?)",
                    String.class,
                    target,
                    target
            );
        } catch (Exception ex) {
            return List.of();
        }
    }

    private void recordAudit(
            UserPrincipal actor,
            Long tenantId,
            String actionType,
            String targetType,
            String targetId,
            String outcome,
            String reason,
            String correlationId
    ) {
        String eventCode = "IAM-M53-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String roleName = actor.getRole() != null ? actor.getRole().name() : "UNKNOWN";
        auditRepository.save(IamM53AuditHistoryEntity.builder()
                .eventCode(eventCode)
                .tenantId(tenantId)
                .actorId(actor.getId())
                .actorRole(roleName)
                .actionType(actionType)
                .targetType(targetType)
                .targetId(targetId)
                .outcome(outcome)
                .reason(reason)
                .correlationId(correlationId)
                .metadataJson("{\"eventCode\":\"" + eventCode + "\"}")
                .occurredAt(Instant.now())
                .build());
        try {
            enterpriseAuditIntegrityService.recordEvent(
                    RecordAuditEventRequest.builder()
                            .eventType("IAM_EXPLORER_" + actionType)
                            .eventCategory("SECURITY")
                            .actorType("USER")
                            .actorId(actor.getId().toString())
                            .companyId(tenantId)
                            .targetResourceType(targetType)
                            .targetResourceId(targetId)
                            .action(actionType)
                            .outcome(outcome)
                            .reason(reason)
                            .correlationId(correlationId)
                            .sourceComponent("IAM_EXPLORER_M53")
                            .metadata(Map.of("eventCode", eventCode))
                            .eventTimestamp(Instant.now())
                            .build(),
                    actor.getUsername(),
                    roleName
            );
        } catch (Exception ignored) {
            // Append-only M53 audit record already persisted
        }
    }

    public static AssignmentRequestResponse toResponse(IamM53AssignmentRequestEntity e) {
        List<String> sod = List.of();
        try {
            if (e.getSodWarningsJson() != null && !e.getSodWarningsJson().isBlank()) {
                sod = MAPPER.readValue(e.getSodWarningsJson(), new TypeReference<>() {});
            }
        } catch (Exception ignored) {
            sod = List.of();
        }
        return new AssignmentRequestResponse(
                e.getId(),
                e.getRequestCode(),
                e.getRequestKind(),
                e.getTargetPrincipalId(),
                e.getTenantId(),
                e.getScopeType(),
                e.getResourceScope(),
                e.getTargetRoleOrPermission(),
                e.getImpactSummary(),
                sod,
                e.getGrantBoundaryStatus(),
                e.getJustification(),
                e.getExpiresAt(),
                e.getRequestedState(),
                e.getApprovedState(),
                e.getProvisioningState(),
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
