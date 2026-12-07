package com.hyrrapp.modules.support.tenant;

import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.support.tenant.dto.CompanyTenantScopeDto;
import com.hyrrapp.modules.support.tenant.service.SupportCompanyMembershipService;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class SupportCompanyMembershipServiceTest {
    private final TenantAuthorizationService authorization = mock(TenantAuthorizationService.class);
    private final TenantSecurityBoundaryService boundary = mock(TenantSecurityBoundaryService.class);
    private final SupportCompanyMembershipService service = new SupportCompanyMembershipService(authorization, boundary);

    @Test
    void acceptsCanonicalTenantOnlyAfterPersistedMembershipCheck() {
        when(authorization.isUserAuthorizedForTenant(12L, 42L)).thenReturn(true);

        service.requireMembership(12L, "COMP-42");

        verify(authorization).isUserAuthorizedForTenant(12L, 42L);
    }

    @Test
    void rejectsCanonicalTenantWhenMembershipIsMissing() {
        when(authorization.isUserAuthorizedForTenant(12L, 42L)).thenReturn(false);

        assertThatThrownBy(() -> service.requireMembership(12L, "COMP-42"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void legacyTenantAliasStillRequiresPersistedMembership() {
        when(boundary.getKnownTenantScopes()).thenReturn(List.of(CompanyTenantScopeDto.builder()
                .companyId("COMP-ACME-CORP").numericCompanyId(1L).build()));
        when(authorization.isUserAuthorizedForTenant(12L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> service.requireMembership(12L, "COMP-ACME-CORP"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void acceptsNumericTenantOnlyAfterPersistedMembershipCheck() {
        when(authorization.isUserAuthorizedForTenant(12L, 1L)).thenReturn(true);

        service.requireMembership(12L, "1");

        verify(authorization).isUserAuthorizedForTenant(12L, 1L);
    }

    @Test
    void rejectsNumericTenantWhenMembershipIsMissing() {
        when(authorization.isUserAuthorizedForTenant(12L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> service.requireMembership(12L, "1"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void unknownAliasCannotBeAuthorizedByAuthenticationAlone() {
        when(boundary.getKnownTenantScopes()).thenReturn(List.of());

        assertThatThrownBy(() -> service.requireMembership(12L, "COMP-UNKNOWN"))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(authorization);
    }
}
