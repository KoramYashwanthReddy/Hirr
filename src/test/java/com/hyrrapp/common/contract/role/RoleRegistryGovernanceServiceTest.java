package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RoleRegistryGovernanceServiceTest {
    @Test void controlledAuthorityCreatesDraftVersionAndRequestsAudit() {
        var jdbc = mock(JdbcTemplate.class);
        var authority = mock(RoleRegistryMutationAuthority.class);
        var audit = mock(EnterpriseAuditIntegrityService.class);
        var service = new RoleRegistryGovernanceService(jdbc, authority, mock(TenantAuthorizationService.class), audit);
        var actor = UserPrincipal.builder().id(1L).email("test@example.test").role(Role.USER).enabled(true).build();
        var input = new RoleRegistryGovernanceService.CreateDraft("CORE_SYSTEM", "USER", null, "GENERAL", "IAM", "test", "test", true, "test", "test");
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(7L);
        var result = service.createDraft(input, actor);
        assertEquals(7L, result.id());
        assertEquals("CORE_SYSTEM:USER", result.canonicalId());
        assertEquals(1L, result.revision());
        verify(authority).requireCreate(actor, null, true);
        verify(jdbc).update(anyString(), any(Object[].class));
        verify(audit).recordEvent(any(), eq(actor.getUsername()), eq("USER"));
    }

    @Test void auditFailureIsNotSwallowed() {
        var jdbc = mock(JdbcTemplate.class);
        var authority = mock(RoleRegistryMutationAuthority.class);
        var audit = mock(EnterpriseAuditIntegrityService.class);
        var service = new RoleRegistryGovernanceService(jdbc, authority, mock(TenantAuthorizationService.class), audit);
        var actor = UserPrincipal.builder().id(1L).email("test@example.test").role(Role.USER).enabled(true).build();
        var input = new RoleRegistryGovernanceService.CreateDraft("CORE_SYSTEM", "USER", null, "GENERAL", "IAM", "test", "test", true, "test", "test");
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(7L);
        when(audit.recordEvent(any(), anyString(), anyString())).thenThrow(new IllegalStateException("audit unavailable"));
        assertThrows(IllegalStateException.class, () -> service.createDraft(input, actor));
    }

    @Test void missingMutationAuthorityDeniesWithoutWritingOrAuditing() {
        var jdbc = mock(JdbcTemplate.class);
        var audit = mock(EnterpriseAuditIntegrityService.class);
        var service = new RoleRegistryGovernanceService(jdbc, new RoleRegistryMutationAuthority(), mock(TenantAuthorizationService.class), audit);
        var actor = UserPrincipal.builder().id(1L).email("test@example.test").role(Role.SUPER_ADMIN).enabled(true).build();
        var input = new RoleRegistryGovernanceService.CreateDraft("CORE_SYSTEM", "USER", null, "GENERAL", "IAM", "test", "test", true, "test", "test");
        assertThrows(AccessDeniedException.class, () -> service.createDraft(input, actor));
        verifyNoInteractions(jdbc, audit);
    }
}
