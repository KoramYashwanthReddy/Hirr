package com.hyrrapp.common.contract.role;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import java.time.Instant;

/** Resolves only activated, unexpired, persisted authority.  There is no role-name bypass. */
@Component
public class RoleRegistryMutationAuthority {
    private final JdbcTemplate jdbc;

    @Autowired
    public RoleRegistryMutationAuthority(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Compatibility constructor used by legacy denial-path tests. */
    public RoleRegistryMutationAuthority() { this.jdbc = null; }

    public void requireCreate(UserPrincipal actor, Long tenantId, boolean protectedRole) {
        require(actor, tenantId, "CREATE_DRAFT", protectedRole);
    }

    public void require(UserPrincipal actor, Long tenantId, String operation, boolean protectedRole) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired() || jdbc == null) {
            throw new AccessDeniedException("Canonical role mutation authority is unavailable");
        }
        if (protectedRole) throw new AccessDeniedException("Protected role changes require a separate protected-role control");
        Integer count = jdbc.queryForObject("""
                SELECT count(*) FROM iam_role_registry_authorities a
                 JOIN iam_role_registry_governance_approvals p ON p.request_id=a.request_id
                WHERE a.requester_id=? AND a.operation_scope=? AND a.status='ACTIVE'
                  AND a.valid_from <= ? AND a.valid_until > ?
                  AND a.tenant_id IS NOT DISTINCT FROM ?
                """, Integer.class, actor.getId(), operation, Instant.now(), Instant.now(), tenantId);
        if (count == null || count != 1) throw new AccessDeniedException("No active governed mutation authority for this scope");
    }
}
