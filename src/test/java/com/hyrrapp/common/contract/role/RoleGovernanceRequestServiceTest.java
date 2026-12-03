package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoleGovernanceRequestServiceTest {
    @Test void nonSuperAdminCannotSubmitEvenWithValidRequest() {
        var jdbc = mock(JdbcTemplate.class);
        var audit = mock(EnterpriseAuditIntegrityService.class);
        var service = new RoleGovernanceRequestService(jdbc, mock(TenantAuthorizationService.class), audit);
        var actor = UserPrincipal.builder().id(1L).enabled(true).role(Role.ADMIN).build();
        assertThrows(AccessDeniedException.class, () -> service.submit(new RoleGovernanceRequestService.Request(null, 60, "reason", "correlation"), actor));
        verifyNoInteractions(jdbc, audit);
    }

    @Test void durationBeyondTwentyFourHoursIsRejected() {
        var jdbc = mock(JdbcTemplate.class);
        var service = new RoleGovernanceRequestService(jdbc, mock(TenantAuthorizationService.class), mock(EnterpriseAuditIntegrityService.class));
        var actor = UserPrincipal.builder().id(1L).enabled(true).role(Role.SUPER_ADMIN).build();
        assertThrows(com.hyrrapp.common.exception.BadRequestException.class, () -> service.submit(new RoleGovernanceRequestService.Request(null, 1441, "reason", "correlation"), actor));
        verifyNoInteractions(jdbc);
    }
}
