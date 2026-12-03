package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/** Request approval and activation are deliberately separate; only this service writes authority state. */
@Service
@RequiredArgsConstructor
public class RoleRegistryAuthorityService {
    private static final Set<String> SCOPES = Set.of("CREATE_DRAFT", "UPDATE_METADATA", "TRANSITION_LIFECYCLE", "MANAGE_MAPPING");
    private final JdbcTemplate jdbc;
    private final EnterpriseAuditIntegrityService audit;

    @Transactional
    public long approve(long requestId, long expectedVersion, Instant expiresAt, String justification, String evidenceRef, UserPrincipal approver) {
        requireEligible(approver);
        if (requestId <= 0 || expectedVersion < 0 || expiresAt == null || !text(justification, 500) || !text(evidenceRef, 160)) throw new BadRequestException("Invalid approval");
        var request = jdbc.queryForList("SELECT requester_id, tenant_id, operation_scope, requested_at, requested_expires_at FROM iam_role_registry_governance_requests WHERE id=? AND status='PENDING' AND version=? FOR UPDATE", requestId, expectedVersion);
        if (request.size() != 1) throw new BadRequestException("Governance request is unavailable or stale");
        Map<String, Object> row = request.getFirst();
        long requesterId = ((Number) row.get("requester_id")).longValue();
        if (requesterId == approver.getId()) throw new AccessDeniedException("Self-approval is prohibited");
        Integer eligibility = jdbc.queryForObject("SELECT count(*) FROM iam_role_registry_approver_eligibilities WHERE user_id=? AND tenant_id IS NOT DISTINCT FROM ? AND operation_scope=? AND status='ACTIVE' AND valid_from <= ? AND valid_until > ?", Integer.class, approver.getId(), row.get("tenant_id"), row.get("operation_scope"), Instant.now(), Instant.now());
        if (eligibility == null || eligibility != 1) throw new AccessDeniedException("Independent approver eligibility is unavailable");
        Instant requestExpiry = ((java.sql.Timestamp) row.get("requested_expires_at")).toInstant();
        if (!expiresAt.isAfter(Instant.now()) || expiresAt.isAfter(requestExpiry)) throw new BadRequestException("Approval validity exceeds the request");
        Long approvalId = jdbc.queryForObject("INSERT INTO iam_role_registry_governance_approvals(request_id,approver_id,request_version,approved_expires_at,justification,evidence_ref) VALUES (?,?,?,?,?,?) RETURNING id", Long.class, requestId, approver.getId(), expectedVersion, expiresAt, justification, evidenceRef);
        if (approvalId == null) throw new IllegalStateException("Approval persistence failed");
        int changed = jdbc.update("UPDATE iam_role_registry_governance_requests SET status='APPROVED', version=version+1 WHERE id=? AND version=?", requestId, expectedVersion);
        if (changed != 1) throw new BadRequestException("Approval replay detected");
        audit(approver, (Long) row.get("tenant_id"), "ROLE_REGISTRY_REQUEST_APPROVED", requestId, justification);
        return approvalId;
    }

    @Transactional
    public long activate(long requestId, long approvalId, UserPrincipal operator) {
        requireEligible(operator);
        // Account IDs do not establish distinct people or trusted operator authority.
        // Activation must remain unavailable until an independent verifier is integrated.
        requireTrustedInitialization();
        var rows = jdbc.queryForList("SELECT r.requester_id,r.tenant_id,r.operation_scope,p.approver_id,p.approved_expires_at FROM iam_role_registry_governance_requests r JOIN iam_role_registry_governance_approvals p ON p.request_id=r.id WHERE r.id=? AND p.id=? AND r.status='APPROVED' AND p.consumed_at IS NULL FOR UPDATE", requestId, approvalId);
        if (rows.size() != 1) throw new BadRequestException("Approved governance request is unavailable");
        Map<String, Object> row = rows.getFirst();
        long requester = ((Number) row.get("requester_id")).longValue();
        long approver = ((Number) row.get("approver_id")).longValue();
        if (operator.getId() == requester || operator.getId() == approver) throw new AccessDeniedException("Activation requires a distinct operator");
        Instant expiry = ((java.sql.Timestamp) row.get("approved_expires_at")).toInstant();
        if (!expiry.isAfter(Instant.now()) || !SCOPES.contains((String) row.get("operation_scope"))) throw new BadRequestException("Approval is expired or invalid");
        Long id = jdbc.queryForObject("INSERT INTO iam_role_registry_authorities(request_id,requester_id,approver_id,tenant_id,operation_scope,status,valid_from,valid_until,activated_at) VALUES (?,?,?,?,?,'ACTIVE',?,?,?) RETURNING id", Long.class, requestId, requester, approver, row.get("tenant_id"), row.get("operation_scope"), Instant.now(), expiry, Instant.now());
        if (id == null) throw new IllegalStateException("Authority activation failed");
        jdbc.update("UPDATE iam_role_registry_governance_approvals SET consumed_at=? WHERE id=? AND consumed_at IS NULL", Instant.now(), approvalId);
        jdbc.update("UPDATE iam_role_registry_governance_requests SET status='ACTIVATED', version=version+1 WHERE id=?", requestId);
        audit(operator, (Long) row.get("tenant_id"), "ROLE_REGISTRY_AUTHORITY_ACTIVATED", id, "Independently approved governed authority activated");
        return id;
    }

    @Transactional
    public void revoke(long authorityId, long expectedVersion, String reason, UserPrincipal actor) {
        requireEligible(actor); if (authorityId <= 0 || expectedVersion < 0 || !text(reason, 500)) throw new BadRequestException("Invalid authority revocation");
        int changed = jdbc.update("UPDATE iam_role_registry_authorities SET status='REVOKED',revoked_at=?,revoked_by=?,revocation_reason=?,version=version+1 WHERE id=? AND version=? AND status IN ('ACTIVE','SUSPENDED','APPROVED')", Instant.now(), actor.getId(), reason, authorityId, expectedVersion);
        if (changed != 1) throw new BadRequestException("Authority is unavailable or stale");
        audit(actor, null, "ROLE_REGISTRY_AUTHORITY_REVOKED", authorityId, reason);
    }
    private void requireEligible(UserPrincipal actor) { if (actor == null || actor.getId() == null || actor.getRole() != Role.SUPER_ADMIN || !actor.isEnabled() || !actor.isAccountNonLocked() || !actor.isAccountNonExpired()) throw new AccessDeniedException("Eligible operator is required"); }
    private void requireTrustedInitialization() { throw new AccessDeniedException("Trusted initialization and canonical-person verification are unavailable"); }
    private boolean text(String value, int max) { return value != null && !value.isBlank() && value.length() <= max; }
    private void audit(UserPrincipal actor, Long tenantId, String event, long targetId, String reason) { audit.recordEvent(RecordAuditEventRequest.builder().eventType(event).eventCategory("SECURITY").actorType("USER").actorId(actor.getId().toString()).companyId(tenantId).targetResourceType("ROLE_REGISTRY_AUTHORITY").targetResourceId(Long.toString(targetId)).action(event).outcome("SUCCESS").reason(reason).sourceComponent("ROLE_REGISTRY").metadata(Map.of()).eventTimestamp(Instant.now()).build(), actor.getUsername(), actor.getRole().name()); }
}
