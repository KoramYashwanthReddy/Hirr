package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CanonicalRolePersistenceTest {
    @Test void tenantReadRequiresVerifiedMembershipAndIsScoped() {
        var roles = mock(CanonicalRoleRepository.class);
        var tenants = mock(TenantAuthorizationService.class);
        var actor = UserPrincipal.builder().id(1L).role(Role.USER).enabled(true).build();
        when(roles.findByTenantIdOrderByIdAsc(eq(42L), any())).thenReturn(Page.empty());
        var service = new RoleRegistryService(roles, mock(LegacyRoleMappingRepository.class), tenants);
        assertTrue(service.persistedDefinitions(42L, 0, 20, actor).isEmpty());
        verify(tenants).validateTenantAccess(42L, actor);
        verify(roles).findByTenantIdOrderByIdAsc(eq(42L), any());
        assertFalse(service.policy().productionActivationEnabled());
    }

    @Test void platformReadDeniesOrdinaryPrincipal() {
        var roles = mock(CanonicalRoleRepository.class);
        var actor = UserPrincipal.builder().id(1L).role(Role.USER).enabled(true).build();
        var service = new RoleRegistryService(roles, mock(LegacyRoleMappingRepository.class), mock(TenantAuthorizationService.class));
        assertThrows(AccessDeniedException.class, () -> service.persistedDefinitions(null, 0, 20, actor));
        verifyNoInteractions(roles);
    }
}
