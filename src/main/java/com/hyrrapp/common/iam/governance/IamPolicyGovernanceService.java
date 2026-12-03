package com.hyrrapp.common.iam.governance;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.matrix.IamPermissionCatalogService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

import static com.hyrrapp.common.iam.governance.IamGovernanceModels.*;

@Service
@RequiredArgsConstructor
public class IamPolicyGovernanceService {

    private final JdbcTemplate jdbcTemplate;
    private final IamAdminSecurityService securityService;
    private final IamPermissionCatalogService catalogService;
    private final IamM55PolicyChangeRequestRepository requestRepository;
    private final IamM55AuditHistoryRepository auditRepository;
    private final EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;

    @Transactional(readOnly = true)
    public List<PolicyVersionSummary> listPolicyVersions(Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        List<PolicyVersionSummary> list = new ArrayList<>();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT policy_id, version_number, state, company_id, change_risk, created_at " +
                        "FROM iam_policy_governance_versions ORDER BY created_at DESC, id DESC"
        );
        for (Map<String, Object> r : rows) {
            String policyId = String.valueOf(r.get("policy_id"));
            String versionNum = String.valueOf(r.get("version_number"));
            String state = String.valueOf(r.get("state"));
            Object companyId = r.get("company_id");
            String risk = r.get("change_risk") != null ? String.valueOf(r.get("change_risk")) : "UNKNOWN";
            list.add(new PolicyVersionSummary(
                    policyId,
                    "V" + versionNum,
                    state,
                    "SHADOW_FAIL_CLOSED",
                    companyId == null ? "PLATFORM" : "COMPANY:" + companyId,
                    "Policy " + policyId + " v" + versionNum + " (risk=" + risk + ")",
                    false,
                    toInstant(r.get("created_at"))
            ));
        }
        if (list.isEmpty()) {
            list.add(new PolicyVersionSummary(
                    "HIR_IAM_BASELINE_POLICY",
                    "V1.0.0",
                    "APPROVED_SHADOW_ONLY",
                    "FAIL_CLOSED_NO_GO",
                    "PLATFORM",
                    "Approved authorization policy V1.0.0 (delegation disabled, IAM-R1..IAM-R6 NO-GO)",
                    false,
                    Instant.now()
            ));
        }
        return list;
    }

    @Transactional(readOnly = true)
    public PolicySimulationResponse simulatePolicy(PolicySimulationRequest request, UserPrincipal actor) {
        securityService.requireReadAccess(request.tenantId(), actor);
        List<String> warnings = new ArrayList<>();
        boolean isProtected = catalogService.isProtectedPermissionKey(request.targetPermission());
        if (isProtected) {
            warnings.add("Protected permission requires dual-control and cannot be granted by standard policy.");
        }
        String outcome = isProtected ? "DENY_PROTECTED" : "SIMULATED_SHADOW_ONLY";
        return new PolicySimulationResponse(
                request.policyKey(),
                request.candidateVersion(),
                true,
                outcome,
                warnings,
                List.of(
                        "Simulation is strictly isolated from live authorization decisions.",
                        "Live effective policy enforcement remains NO-GO until IAM-R1..IAM-R6 close."
                )
        );
    }

    @Transactional(readOnly = true)
    public PolicyVersionComparison compareVersions(
            String policyKey,
            String baseVersion,
            String targetVersion,
            Long tenantId,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        List<PolicyVersionSummary> all = listPolicyVersions(tenantId, actor);
        String baseStatus = all.stream().filter(p -> p.policyKey().equals(policyKey) && p.version().equals(baseVersion))
                .map(PolicyVersionSummary::status).findFirst().orElse("UNKNOWN");
        String targetStatus = all.stream().filter(p -> p.policyKey().equals(policyKey) && p.version().equals(targetVersion))
                .map(PolicyVersionSummary::status).findFirst().orElse("CANDIDATE");

        return new PolicyVersionComparison(
                policyKey,
                baseVersion,
                targetVersion,
                baseStatus,
                targetStatus,
                List.of(
                        "Version: " + baseVersion + " -> " + targetVersion,
                        "Status: " + baseStatus + " -> " + targetStatus,
                        "Runtime enforcement: NO-GO (fail-closed)"
                )
        );
    }

    @Transactional
    public PolicyChangeRequestResponse submitPolicyRequest(CreatePolicyChangeRequest req, UserPrincipal actor) {
        securityService.revalidateForMutation(req.tenantId(), actor);
        IamM55PolicyChangeRequestEntity saved = requestRepository.save(
                IamM55PolicyChangeRequestEntity.builder()
                        .requestCode("IAM-M55-POL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .tenantId(req.tenantId())
                        .scopeType(req.tenantId() == null ? "PLATFORM" : "COMPANY")
                        .requestKind(req.requestKind())
                        .policyKey(req.policyKey().trim())
                        .targetVersion(req.targetVersion().trim())
                        .conditionsJson(req.conditionsJson() == null || req.conditionsJson().isBlank() ? "{}" : req.conditionsJson())
                        .impactSummary(req.requestKind() + " for policy " + req.policyKey() + " (" + req.targetVersion() + ")")
                        .justification(req.justification())
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .publishedState("NOT_PUBLISHED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(PolicyRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(req.correlationId())
                        .build()
        );
        recordAudit(actor, req.tenantId(), req.requestKind().name() + "_REQUESTED", "POLICY", req.policyKey(), "SUCCESS", req.justification(), req.correlationId());
        return toResponse(saved);
    }

    @Transactional
    public PolicyChangeRequestResponse decidePolicyRequest(long requestId, PolicyDecisionRequest req, UserPrincipal actor) {
        IamM55PolicyChangeRequestEntity entity = requestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Policy change request not found: " + requestId));
        securityService.revalidateForMutation(entity.getTenantId(), actor);

        if (entity.getVersion() != req.expectedVersion()) {
            throw new BadRequestException("Stale policy request version");
        }
        if (entity.getStatus() != PolicyRequestStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Policy request is no longer pending approval");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId())) {
            throw new AccessDeniedException("Self-approval of policy governance request is prohibited");
        }

        entity.setApproverId(actor.getId());
        entity.setDecisionReason(req.reason());
        entity.setApprovedAt(Instant.now());
        if (req.approve()) {
            entity.setApprovedState("APPROVED");
            entity.setStatus(PolicyRequestStatus.APPROVED);
        } else {
            entity.setApprovedState("REJECTED");
            entity.setStatus(PolicyRequestStatus.REJECTED);
        }
        IamM55PolicyChangeRequestEntity saved = requestRepository.save(entity);
        recordAudit(actor, entity.getTenantId(), req.approve() ? "POLICY_REQUEST_APPROVED" : "POLICY_REQUEST_REJECTED", "POLICY_REQUEST", entity.getRequestCode(), "SUCCESS", req.reason(), req.correlationId());
        return toResponse(saved);
    }

    @Transactional
    public PolicyChangeRequestResponse publishPolicyRequest(long requestId, PolicyPublishRequest req, UserPrincipal actor) {
        IamM55PolicyChangeRequestEntity entity = requestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Policy change request not found: " + requestId));
        securityService.revalidateForMutation(entity.getTenantId(), actor);

        if (entity.getVersion() != req.expectedVersion()) {
            throw new BadRequestException("Stale policy request version");
        }
        if (entity.getStatus() != PolicyRequestStatus.APPROVED) {
            throw new BadRequestException("Policy request must be independently approved before publishing");
        }
        if (Objects.equals(entity.getRequesterId(), actor.getId()) || Objects.equals(entity.getApproverId(), actor.getId())) {
            throw new AccessDeniedException("Policy publication requires an operator distinct from requester and approver");
        }

        entity.setExecutorId(actor.getId());
        entity.setPublishedAt(Instant.now());
        entity.setPublishedState("BLOCKED");
        entity.setEffectiveState("NOT_EFFECTIVE");
        entity.setStatus(PolicyRequestStatus.EXECUTION_BLOCKED);
        entity.setExecutionBlockerReason("NO-GO: Policy publication and live enforcement remain blocked until IAM-R1..IAM-R6 close.");
        requestRepository.save(entity);

        recordAudit(actor, entity.getTenantId(), "POLICY_PUBLISH_BLOCKED", "POLICY_REQUEST", entity.getRequestCode(), "BLOCKED", entity.getExecutionBlockerReason(), req.correlationId());
        throw new AccessDeniedException(entity.getExecutionBlockerReason());
    }

    @Transactional(readOnly = true)
    public PageResponse<PolicyChangeRequestResponse> listPolicyRequests(
            Long tenantId,
            PolicyRequestStatus status,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        var res = requestRepository.findFiltered(tenantId, status, PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))));
        return PageResponse.<PolicyChangeRequestResponse>builder()
                .content(res.getContent().stream().map(IamPolicyGovernanceService::toResponse).toList())
                .page(res.getNumber())
                .size(res.getSize())
                .totalElements(res.getTotalElements())
                .totalPages(res.getTotalPages())
                .first(res.isFirst())
                .last(res.isLast())
                .build();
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
        String eventCode = "IAM-M55-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String roleName = actor.getRole() != null ? actor.getRole().name() : "UNKNOWN";
        auditRepository.save(IamM55AuditHistoryEntity.builder()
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
                            .eventType("IAM_GOV_" + actionType)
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
                            .sourceComponent("IAM_GOVERNANCE_M55")
                            .metadata(Map.of("eventCode", eventCode))
                            .eventTimestamp(Instant.now())
                            .build(),
                    actor.getUsername(),
                    roleName
            );
        } catch (Exception ignored) {
            // Append-only M55 audit record already persisted
        }
    }

    private Instant toInstant(Object val) {
        if (val instanceof Timestamp ts) return ts.toInstant();
        if (val instanceof java.time.OffsetDateTime odt) return odt.toInstant();
        if (val instanceof Instant inst) return inst;
        return null;
    }

    public static PolicyChangeRequestResponse toResponse(IamM55PolicyChangeRequestEntity e) {
        return new PolicyChangeRequestResponse(
                e.getId(), e.getRequestCode(), e.getTenantId(), e.getScopeType(), e.getRequestKind(),
                e.getPolicyKey(), e.getTargetVersion(), e.getImpactSummary(), e.getJustification(),
                e.getRequestedState(), e.getApprovedState(), e.getPublishedState(), e.getEffectiveState(),
                e.getStatus(), e.getRequesterId(), e.getApproverId(), e.getExecutorId(),
                e.getDecisionReason(), e.getExecutionBlockerReason(), e.getCorrelationId(),
                e.getRequestedAt(), e.getApprovedAt(), e.getPublishedAt(), e.getVersion()
        );
    }
}
