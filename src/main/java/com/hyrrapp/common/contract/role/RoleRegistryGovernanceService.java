package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/** Creates draft registry evidence only; it does not grant or activate access. */
@Service
@RequiredArgsConstructor
public class RoleRegistryGovernanceService {
    private static final Set<String> CLASSIFICATIONS = Set.of("PLATFORM", "SYSTEM", "COMPANY", "RECRUITMENT", "SUPPORT", "BILLING", "SECURITY", "SPECIALIST", "GENERAL");
    private final JdbcTemplate jdbc;
    private final RoleRegistryMutationAuthority authority;
    private final TenantAuthorizationService tenants;
    private final EnterpriseAuditIntegrityService audit;

    public record CreateDraft(String namespace, String code, Long tenantId, String classification,
                              String owner, String provenance, String description, boolean protectedRole,
                              String reason, String correlationId) { }
    public record CreatedRole(long id, String canonicalId, long revision) { }

    @Transactional
    public CreatedRole createDraft(CreateDraft command, UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
        if (command == null) throw new BadRequestException("Role definition is required");
        if (command.tenantId() != null) {
            if (!command.tenantId().equals(TenantContextHolder.getTenantId())) throw new AccessDeniedException("Verified tenant context is required");
            tenants.validateTenantAccess(command.tenantId(), actor);
        }
        authority.requireCreate(actor, command.tenantId(), command.protectedRole());
        validate(command);
        String id = command.namespace() + ":" + command.code();
        Long roleId = jdbc.queryForObject("INSERT INTO iam_canonical_roles (canonical_id,namespace,role_code,tenant_id,scope_type,classification,owner,provenance,description,protected_role,lifecycle,version,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,'DRAFT',0,?) RETURNING id",
                Long.class, id, command.namespace(), command.code(), command.tenantId(), command.tenantId() == null ? "PLATFORM" : "TENANT",
                command.classification(), command.owner(), command.provenance(), command.description(), command.protectedRole(), Instant.now());
        if (roleId == null) throw new IllegalStateException("Role creation did not return an identifier");
        jdbc.update("INSERT INTO iam_canonical_role_versions(role_id,revision,snapshot,actor_id,reason,created_at) SELECT id,1,row_to_json(r)::text,?,?,? FROM iam_canonical_roles r WHERE id = ?",
                actor.getId(), command.reason(), Instant.now(), roleId);
        audit.recordEvent(RecordAuditEventRequest.builder().eventType("CANONICAL_ROLE_CREATED").eventCategory("SECURITY")
                .actorType("USER").actorId(actor.getId().toString()).companyId(command.tenantId())
                .targetResourceType("CANONICAL_ROLE").targetResourceId(id).action("CREATE_DRAFT").outcome("SUCCESS")
                .reason(command.reason()).correlationId(command.correlationId()).sourceComponent("ROLE_REGISTRY")
                .metadata(Map.of("revision", 1, "lifecycle", "DRAFT")).eventTimestamp(Instant.now()).build(),
                actor.getUsername(), actor.getRole() == null ? "UNKNOWN" : actor.getRole().name());
        return new CreatedRole(roleId, id, 1);
    }

    private void validate(CreateDraft c) {
        if (c.namespace() == null || !c.namespace().matches("[A-Z][A-Z0-9_]{0,59}")
                || c.code() == null || !c.code().matches("[A-Z][A-Z0-9_]{0,79}")
                || c.classification() == null || !CLASSIFICATIONS.contains(c.classification())
                || !validText(c.owner(), 160) || !validText(c.provenance(), 500)
                || !validText(c.description(), 1000) || !validText(c.reason(), 500)
                || !validText(c.correlationId(), 120) || (c.tenantId() != null && c.tenantId() <= 0)) {
            throw new BadRequestException("Invalid role definition");
        }
    }

    private boolean validText(String text, int max) { return text != null && !text.isBlank() && text.length() <= max; }
}
