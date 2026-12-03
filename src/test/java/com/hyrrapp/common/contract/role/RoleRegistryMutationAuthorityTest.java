package com.hyrrapp.common.contract.role;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RoleRegistryMutationAuthorityTest {
    private final UserPrincipal actor = UserPrincipal.builder().id(42L).role(Role.SUPER_ADMIN).enabled(true).build();

    @Test void requiresOneActivePersistedAuthorityAndNeverTrustsRoleNameAlone() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        RoleRegistryMutationAuthority authority = new RoleRegistryMutationAuthority(jdbc);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        assertThrows(AccessDeniedException.class, () -> authority.requireCreate(actor, null, false));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);
        assertDoesNotThrow(() -> authority.requireCreate(actor, null, false));
    }

    @Test void protectedRoleChangesRemainDeniedWithoutASeparateControl() {
        RoleRegistryMutationAuthority authority = new RoleRegistryMutationAuthority(mock(JdbcTemplate.class));
        assertThrows(AccessDeniedException.class, () -> authority.requireCreate(actor, null, true));
    }
}
