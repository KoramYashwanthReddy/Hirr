package com.hyrrapp.common.iam.analytics;

import com.hyrrapp.common.audit.repository.AuditPlatformEventRepository;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.sql.Date;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AuthorizationActivityServiceTest {
    private final AuditPlatformEventRepository events = mock(AuditPlatformEventRepository.class);
    private final TenantAuthorizationService tenants = mock(TenantAuthorizationService.class);
    private final AuthorizationActivityService service = new AuthorizationActivityService(events, tenants);
    private final Instant from = Instant.parse("2026-12-01T00:00:00Z");
    private final Instant to = Instant.parse("2026-12-03T00:00:00Z");

    @Test
    void aggregatesOnlyRecordedOutcomesAndPreservesUnknownOutcomes() {
        UserPrincipal actor = mock(UserPrincipal.class);
        when(actor.getRole()).thenReturn(Role.SECURITY_ADMIN);
        when(events.authorizationOutcomeCounts(null, from, to)).thenReturn(List.of(
                new Object[]{"ALLOWED", 4L}, new Object[]{"DENIED", 2L}, new Object[]{"ERROR", 1L}));
        when(events.authorizationDailyCounts(null, from, to)).thenReturn(List.of(
                new Object[]{Date.valueOf("2026-12-01"), "ALLOWED", 4L},
                new Object[]{Date.valueOf("2026-12-01"), "DENIED", 2L},
                new Object[]{Date.valueOf("2026-12-02"), "ERROR", 1L}));
        when(events.authorizationSourceCounts(null, from, to)).thenReturn(List.<Object[]>of(
                new Object[]{"IAM_ENGINE", 7L}));
        when(events.latestAuthorizationEvent(null, from, to)).thenReturn(Instant.parse("2026-12-02T10:00:00Z"));

        var result = service.activity(null, from, to, actor);

        assertEquals("AUDIT_EVENTS_ONLY", result.coverageStatus());
        assertEquals(7, result.recordedAuthorizationEvents());
        assertEquals(4, result.allowed());
        assertEquals(2, result.denied());
        assertEquals(1, result.other());
        assertEquals(2, result.daily().size());
        assertEquals(6, result.daily().getFirst().allowed() + result.daily().getFirst().denied());
        assertEquals("IAM_ENGINE", result.sources().getFirst().sourceComponent());
    }

    @Test
    void noRecordedEventsMeansInsufficientData() {
        UserPrincipal actor = mock(UserPrincipal.class);
        when(actor.getRole()).thenReturn(Role.AUDIT_ADMIN);
        var result = service.activity(null, from, to, actor);
        assertEquals("INSUFFICIENT_DATA", result.coverageStatus());
        assertEquals(0, result.recordedAuthorizationEvents());
    }

    @Test
    void companyReaderRequiresMembershipAndPlatformScopeRequiresGovernanceRole() {
        UserPrincipal actor = mock(UserPrincipal.class);
        when(actor.getRole()).thenReturn(Role.USER);
        assertThrows(AccessDeniedException.class, () -> service.activity(null, from, to, actor));
        service.activity(42L, from, to, actor);
        verify(tenants).requireTenantRole(eq(42L), eq(actor),
                eq(CompanyRole.COMPANY_OWNER), eq(CompanyRole.COMPANY_ADMIN));
    }

    @Test
    void invalidAndUnboundedRangesAreRejectedBeforeQuery() {
        UserPrincipal actor = mock(UserPrincipal.class);
        assertThrows(BadRequestException.class, () -> service.activity(null, to, from, actor));
        assertThrows(BadRequestException.class, () -> service.activity(null, from, from.plusSeconds(91L * 86400), actor));
        verifyNoInteractions(events);
    }
}
