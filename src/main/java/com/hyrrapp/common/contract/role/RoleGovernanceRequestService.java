package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/** Persists requests only; neither submission nor revocation grants authority. */
@Service
@RequiredArgsConstructor
public class RoleGovernanceRequestService {
    private final JdbcTemplate jdbc;
    private final TenantAuthorizationService tenants;
    private final EnterpriseAuditIntegrityService audit;

    public record Request(Long tenantId, int durationMinutes, String reason, String correlationId) { }
    public record Submitted(long id, Instant requestedAt, Instant expiresAt) { }

    @Transactional
    public Submitted submit(Request request, UserPrincipal actor) {
        requireActor(actor);
        if (request == null || request.durationMinutes() <= 0 || request.durationMinutes() > 1440
                || !validText(request.reason(), 500) || !validText(request.correlationId(), 120)) {
            throw new BadRequestException("Invalid governance request");
        }
        requireTenant(request.tenantId(), actor);
        Instant now = Instant.now();
        Instant expires = now.plus(Duration.ofMinutes(request.durationMinutes()));
        Long id = jdbc.queryForObject("INSERT INTO iam_role_registry_governance_requests (requester_id,tenant_id,operation_scope,status,reason,correlation_id,requested_at,requested_expires_at,version) VALUES (?,?,'CREATE_DRAFT','PENDING',?,?,?,?,0) RETURNING id",
                Long.class, actor.getId(), request.tenantId(), request.reason(), request.correlationId(), now, expires);
        if (id == null) throw new IllegalStateException("Request creation failed");
        record(actor, request.tenantId(), id, "REQUEST", request.reason(), request.correlationId(), now);
        return new Submitted(id, now, expires);
    }

    @Transactional
    public void revoke(long requestId, Long tenantId, long expectedVersion, String reason, String correlationId, UserPrincipal actor) {
        requireActor(actor);
        if (requestId <= 0 || expectedVersion < 0 || !validText(reason, 500) || !validText(correlationId, 120)) throw new BadRequestException("Invalid revocation request");
        requireTenant(tenantId, actor);
        Instant now = Instant.now();
        int updated = jdbc.update("UPDATE iam_role_registry_governance_requests SET status='REVOKED', revoked_at=?, version=version+1 WHERE id=? AND requester_id=? AND tenant_id IS NOT DISTINCT FROM ? AND status='PENDING' AND version=?",
                now, requestId, actor.getId(), tenantId, expectedVersion);
        if (updated != 1) throw new BadRequestException("Request is unavailable or stale");
        record(actor, tenantId, requestId, "REVOKE", reason, correlationId, now);
    }

    private void requireActor(UserPrincipal actor) {
        if (actor == null || actor.getId() == null || actor.getRole() != Role.SUPER_ADMIN || !actor.isEnabled()
                || !actor.isAccountNonLocked() || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible requester is required");
        }
    }
    private void requireTenant(Long tenantId, UserPrincipal actor) {
        if (tenantId != null) {
            if (!tenantId.equals(TenantContextHolder.getTenantId())) throw new AccessDeniedException("Verified tenant context is required");
            tenants.validateTenantAccess(tenantId, actor);
        }
    }
    private void record(UserPrincipal actor, Long tenantId, Long id, String action, String reason, String correlationId, Instant now) {
        audit.recordEvent(RecordAuditEventRequest.builder().eventType("ROLE_GOVERNANCE_REQUEST_" + action).eventCategory("SECURITY")
                .actorType("USER").actorId(actor.getId().toString()).companyId(tenantId).targetResourceType("ROLE_GOVERNANCE_REQUEST")
                .targetResourceId(id.toString()).action(action).outcome("SUCCESS").reason(reason).correlationId(correlationId)
                .sourceComponent("ROLE_REGISTRY").metadata(Map.of("operation", "CREATE_DRAFT")).eventTimestamp(now).build(), actor.getUsername(), actor.getRole().name());
    }
    private boolean validText(String value, int max) { return value != null && !value.isBlank() && value.length() <= max; }
}
