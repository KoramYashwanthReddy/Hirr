package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RoleRegistryVersionHistoryTest {
    @Test
    void tenantHistoryRequiresMembershipAndReturnsPersistedEvidence() {
        var roles = mock(CanonicalRoleRepository.class);
        var versions = mock(CanonicalRoleVersionRepository.class);
        var tenants = mock(TenantAuthorizationService.class);
        var role = mock(CanonicalRoleEntity.class);
        var version = mock(CanonicalRoleVersionEntity.class);
        var actor = UserPrincipal.builder().id(7L).role(Role.USER).enabled(true).build();
        when(role.getTenantId()).thenReturn(42L);
        when(roles.findById(12L)).thenReturn(Optional.of(role));
        when(version.getRevision()).thenReturn(2L);
        when(version.getSnapshot()).thenReturn("{\"role_code\":\"RECRUITER\"}");
        when(version.getActorId()).thenReturn(7L);
        when(version.getReason()).thenReturn("Governed update");
        when(version.getCreatedAt()).thenReturn(Instant.EPOCH);
        when(versions.findByRoleIdOrderByRevisionDesc(eq(12L), any())).thenReturn(new PageImpl<>(List.of(version)));
        var service = new RoleRegistryService(roles, mock(LegacyRoleMappingRepository.class), tenants, versions);

        var result = service.versions(12L, 0, 20, actor);

        verify(tenants).validateTenantAccess(42L, actor);
        assertEquals(2L, result.getContent().getFirst().revision());
        assertEquals("Governed update", result.getContent().getFirst().reason());
    }

    @Test
    void deniedTenantCannotReadVersionSnapshots() {
        var roles = mock(CanonicalRoleRepository.class);
        var versions = mock(CanonicalRoleVersionRepository.class);
        var tenants = mock(TenantAuthorizationService.class);
        var role = mock(CanonicalRoleEntity.class);
        var actor = UserPrincipal.builder().id(7L).role(Role.USER).enabled(true).build();
        when(role.getTenantId()).thenReturn(42L);
        when(roles.findById(12L)).thenReturn(Optional.of(role));
        doThrow(new AccessDeniedException("wrong tenant")).when(tenants).validateTenantAccess(42L, actor);
        var service = new RoleRegistryService(roles, mock(LegacyRoleMappingRepository.class), tenants, versions);

        assertThrows(AccessDeniedException.class, () -> service.versions(12L, 0, 20, actor));
        verifyNoInteractions(versions);
    }

    @Test
    void ordinaryPrincipalCannotReadPlatformHistory() {
        var roles = mock(CanonicalRoleRepository.class);
        var versions = mock(CanonicalRoleVersionRepository.class);
        var role = mock(CanonicalRoleEntity.class);
        var actor = UserPrincipal.builder().id(7L).role(Role.USER).enabled(true).build();
        when(role.getTenantId()).thenReturn(null);
        when(roles.findById(12L)).thenReturn(Optional.of(role));
        var service = new RoleRegistryService(roles, mock(LegacyRoleMappingRepository.class),
                mock(TenantAuthorizationService.class), versions);

        assertThrows(AccessDeniedException.class, () -> service.versions(12L, 0, 20, actor));
        verifyNoInteractions(versions);
    }
}
