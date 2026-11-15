package com.hyrrapp.modules.support.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.support.admin.dto.*;
import com.hyrrapp.modules.support.admin.service.impl.SupportAdminConfigurationServiceImpl;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.escalation.service.EscalationPolicyService;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.sla.service.SlaPolicyService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Module 51: Support Administration Service & Centralized Configuration Governance Test Suite")
class SupportAdminConfigurationServiceTest {

    private ObjectMapper objectMapper;
    private SlaPolicyService slaPolicyService;
    private BusinessScheduleService businessScheduleService;
    private EscalationPolicyService escalationPolicyService;
    private SupportQueueService supportQueueService;
    private SupportTeamService supportTeamService;

    private SupportAdminConfigurationServiceImpl adminConfigService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        slaPolicyService = Mockito.mock(SlaPolicyService.class);
        businessScheduleService = Mockito.mock(BusinessScheduleService.class);
        escalationPolicyService = Mockito.mock(EscalationPolicyService.class);
        supportQueueService = Mockito.mock(SupportQueueService.class);
        supportTeamService = Mockito.mock(SupportTeamService.class);

        when(slaPolicyService.listPolicies(any(), any(), any(), eq(0), eq(100))).thenReturn(Collections.emptyList());
        when(businessScheduleService.listSchedules(any())).thenReturn(Collections.emptyList());
        when(businessScheduleService.listHolidayCalendars(any())).thenReturn(Collections.emptyList());
        when(escalationPolicyService.listPolicies(any(), any(), any())).thenReturn(Collections.emptyList());
        when(supportQueueService.getAllQueues(any(), any())).thenReturn(Collections.emptyList());
        when(supportTeamService.getTeams(any(), any(), any())).thenReturn(Collections.emptyList());

        adminConfigService = new SupportAdminConfigurationServiceImpl(
                objectMapper,
                slaPolicyService,
                businessScheduleService,
                escalationPolicyService,
                supportQueueService,
                supportTeamService
        );

        adminConfigService.init();
    }

    @Test
    @DisplayName("AC-01 & AC-02: Domain discovery registers all 10 canonical support configuration domains")
    void testInitializationAndCatalogDiscovery() {
        List<ConfigurationDomainMetadataDto> domains = adminConfigService.listDomains(101L, "ROLE_SUPPORT_ADMIN", "GLOBAL");
        assertNotNull(domains);
        assertEquals(10, domains.size());

        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.SLA_POLICIES));
        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.BUSINESS_HOURS));
        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.HOLIDAY_CALENDARS));
        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.ESCALATION_POLICIES));
        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.TICKET_CATEGORIES));
        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.PRIORITY_SEVERITY));
        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.SUPPORT_QUEUES));
        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.SUPPORT_TEAMS));
        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.IDENTITY_RESOLUTION));
        assertTrue(domains.stream().anyMatch(d -> d.getDomainCode() == SupportConfigurationDomain.DELIVERY_POLICIES));
    }

    @Test
    @DisplayName("AC-03: Governance overview returns counts, status, and audit log history")
    void testOverviewMetrics() {
        SupportAdminOverviewDto overview = adminConfigService.getOverview(101L, "ROLE_SUPPORT_ADMIN", "GLOBAL");
        assertNotNull(overview);
        assertEquals(10, overview.getTotalDomainsCount());
        assertEquals(10, overview.getAccessibleDomainsCount());
        assertEquals("HEALTHY", overview.getSystemStatus());
        assertFalse(overview.getRecentAuditChanges().isEmpty());
    }

    @Test
    @DisplayName("AC-04: Domain metadata retrieval and validation of owning service and routes")
    void testDomainMetadataRetrieval() {
        ConfigurationDomainMetadataDto meta = adminConfigService.getDomainMetadata(
                SupportConfigurationDomain.SLA_POLICIES, 101L, "ROLE_SUPPORT_ADMIN", "GLOBAL"
        );
        assertNotNull(meta);
        assertEquals("SlaPolicyService", meta.getOwningService());
        assertEquals("Module 46", meta.getOwnerModule());
        assertTrue(meta.getSupportedOperations().contains("ACTIVATE"));
        assertTrue(meta.getSupportedOperations().contains("DEACTIVATE"));
    }

    @Test
    @DisplayName("AC-05: Pre-validation succeeds for valid configuration payload")
    void testValidationRulesSuccess() {
        SupportConfigValidationRequest request = SupportConfigValidationRequest.builder()
                .domain(SupportConfigurationDomain.SLA_POLICIES)
                .configIdentifier("SLA-VALID-TEST")
                .scopeType(ConfigScopeType.GLOBAL)
                .payloadJson("{\"name\": \"Standard Policy\", \"targetMinutes\": 60}")
                .build();

        SupportConfigValidationResultDto result = adminConfigService.validateConfiguration(
                request, 101L, "Admin User", "ROLE_SUPPORT_ADMIN", "GLOBAL"
        );

        assertTrue(result.isValid());
        assertTrue(result.getErrors().isEmpty());
        assertFalse(result.isConflictDetected());
    }

    @Test
    @DisplayName("AC-06: Pre-validation detects syntax and target minutes zero errors")
    void testValidationRulesSlaTargetMinutesZero() {
        SupportConfigValidationRequest request = SupportConfigValidationRequest.builder()
                .domain(SupportConfigurationDomain.SLA_POLICIES)
                .configIdentifier("SLA-ZERO-TARGET")
                .scopeType(ConfigScopeType.GLOBAL)
                .payloadJson("{\"name\": \"Invalid Policy\", \"targetMinutes\":0}")
                .build();

        SupportConfigValidationResultDto result = adminConfigService.validateConfiguration(
                request, 101L, "Admin User", "ROLE_SUPPORT_ADMIN", "GLOBAL"
        );

        assertFalse(result.isValid());
        assertTrue(result.getErrors().contains("Target minutes must be greater than zero for all commitments"));
    }

    @Test
    @DisplayName("AC-07: Pre-validation detects priority and scope rule conflicts")
    void testValidationRulesConflictDetection() {
        SupportConfigValidationRequest request = SupportConfigValidationRequest.builder()
                .domain(SupportConfigurationDomain.SLA_POLICIES)
                .configIdentifier("CONFLICT_TEST_POLICY")
                .scopeType(ConfigScopeType.GLOBAL)
                .payloadJson("{\"name\": \"Conflicting Policy\", \"targetMinutes\": 120, \"tag\": \"CONFLICT_TEST\"}")
                .build();

        SupportConfigValidationResultDto result = adminConfigService.validateConfiguration(
                request, 101L, "Admin User", "ROLE_SUPPORT_ADMIN", "GLOBAL"
        );

        assertTrue(result.isConflictDetected());
        assertNotNull(result.getConflictDetails());
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("overlaps with existing active rules")));
    }

    @Test
    @DisplayName("AC-08: Administrative operation ACTIVATE delegates cleanly to owning domain service")
    void testExecuteOperationActivate() {
        CentralizedConfigOperationRequest request = CentralizedConfigOperationRequest.builder()
                .domain(SupportConfigurationDomain.SLA_POLICIES)
                .operation("ACTIVATE")
                .configId("SLA-POL-101")
                .reason("Activating updated SLA tier")
                .build();

        CentralizedConfigOperationResultDto result = adminConfigService.executeOperation(
                request, 101L, "Admin User", "ROLE_SUPPORT_ADMIN", "GLOBAL"
        );

        assertTrue(result.isSuccess());
        assertEquals("ACTIVE", result.getResultingStatus());
        assertNotNull(result.getAuditId());
        verify(slaPolicyService).activatePolicy("SLA-POL-101", "Admin User");
    }

    @Test
    @DisplayName("AC-09: Administrative operation DEACTIVATE delegates cleanly to owning domain service")
    void testExecuteOperationDeactivate() {
        CentralizedConfigOperationRequest request = CentralizedConfigOperationRequest.builder()
                .domain(SupportConfigurationDomain.BUSINESS_HOURS)
                .operation("DEACTIVATE")
                .configId("SCHED-OLD-01")
                .reason("Deprecating legacy schedule")
                .build();

        CentralizedConfigOperationResultDto result = adminConfigService.executeOperation(
                request, 101L, "Admin User", "ROLE_SUPPORT_ADMIN", "GLOBAL"
        );

        assertTrue(result.isSuccess());
        assertEquals("INACTIVE", result.getResultingStatus());
        verify(businessScheduleService).deactivateSchedule("SCHED-OLD-01", "Admin User");
    }

    @Test
    @DisplayName("AC-10: Unsupported operations are rejected with UnsupportedOperationException")
    void testExecuteOperationUnsupported() {
        CentralizedConfigOperationRequest request = CentralizedConfigOperationRequest.builder()
                .domain(SupportConfigurationDomain.PRIORITY_SEVERITY)
                .operation("ACTIVATE")
                .configId("PRIORITY-MATRIX")
                .build();

        assertThrows(UnsupportedOperationException.class, () ->
                adminConfigService.executeOperation(request, 101L, "Admin User", "ROLE_SUPPORT_ADMIN", "GLOBAL")
        );
    }

    @Test
    @DisplayName("AC-11: Auditor Zero-Mutation Guard rejects mutation attempt on validation")
    void testAuditorZeroMutationGuardOnValidation() {
        SupportConfigValidationRequest request = SupportConfigValidationRequest.builder()
                .domain(SupportConfigurationDomain.SLA_POLICIES)
                .configIdentifier("SLA-AUDIT-TEST")
                .scopeType(ConfigScopeType.GLOBAL)
                .payloadJson("{\"name\": \"Test\"}")
                .build();

        SecurityException ex = assertThrows(SecurityException.class, () ->
                adminConfigService.validateConfiguration(request, 999L, "Auditor User", "ROLE_SUPPORT_QUALITY_AUDITOR", "GLOBAL")
        );

        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));
    }

    @Test
    @DisplayName("AC-12: Auditor Zero-Mutation Guard rejects administrative operations")
    void testAuditorZeroMutationGuardOnOperation() {
        CentralizedConfigOperationRequest request = CentralizedConfigOperationRequest.builder()
                .domain(SupportConfigurationDomain.SLA_POLICIES)
                .operation("ACTIVATE")
                .configId("SLA-POL-101")
                .build();

        SecurityException ex = assertThrows(SecurityException.class, () ->
                adminConfigService.executeOperation(request, 999L, "Auditor User", "ROLE_SUPPORT_QUALITY_AUDITOR", "GLOBAL")
        );

        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));
    }

    @Test
    @DisplayName("AC-13: Tenant boundary enforcement rejects unauthorized cross-tenant validation")
    void testTenantIsolationScopeCheck() {
        SupportConfigValidationRequest request = SupportConfigValidationRequest.builder()
                .domain(SupportConfigurationDomain.SLA_POLICIES)
                .configIdentifier("SLA-TENANT-X")
                .scopeType(ConfigScopeType.COMPANY)
                .scopeId("COMPANY-999")
                .payloadJson("{\"name\": \"Tenant Policy\"}")
                .build();

        SecurityException ex = assertThrows(SecurityException.class, () ->
                adminConfigService.validateConfiguration(request, 101L, "Tenant User", "ROLE_COMPANY_ADMIN", "COMPANY-111")
        );

        assertTrue(ex.getMessage().contains("Tenant access violation"));
    }

    @Test
    @DisplayName("AC-14: Audit logs record actions and support domain filtering and pagination")
    void testAuditLogFilteringAndPagination() {
        List<SupportAdminAuditLogDto> allAudits = adminConfigService.getAuditLogs(null, null, 0, 10, "GLOBAL");
        assertFalse(allAudits.isEmpty());

        List<SupportAdminAuditLogDto> slaAudits = adminConfigService.getAuditLogs(SupportConfigurationDomain.SLA_POLICIES, null, 0, 10, "GLOBAL");
        assertTrue(slaAudits.stream().allMatch(a -> a.getDomain() == SupportConfigurationDomain.SLA_POLICIES));
    }
}
