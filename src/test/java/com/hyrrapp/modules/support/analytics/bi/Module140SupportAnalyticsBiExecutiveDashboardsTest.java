package com.hyrrapp.modules.support.analytics.bi;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.bi.dto.*;
import com.hyrrapp.modules.support.analytics.bi.entity.SupportBiExportJobEntity;
import com.hyrrapp.modules.support.analytics.bi.repository.SupportBiAuditLedgerRepository;
import com.hyrrapp.modules.support.analytics.bi.repository.SupportBiExportJobRepository;
import com.hyrrapp.modules.support.analytics.bi.service.impl.SupportBiExecutiveAnalyticsServiceImpl;
import com.hyrrapp.modules.support.automation.entity.AutomationEscalationRecordEntity;
import com.hyrrapp.modules.support.automation.entity.AutomationExecutionEntity;
import com.hyrrapp.modules.support.automation.repository.AutomationEscalationRecordRepository;
import com.hyrrapp.modules.support.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.experience.service.CustomerExperienceAnalyticsService;
import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelHandoffEntity;
import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelMessageEntity;
import com.hyrrapp.modules.support.omnichannel.repository.OmnichannelHandoffRepository;
import com.hyrrapp.modules.support.omnichannel.repository.OmnichannelMessageRepository;
import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceArticleMetadataEntity;
import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceEscalationEntity;
import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceSessionSnapshotEntity;
import com.hyrrapp.modules.support.selfservice.portal.repository.SelfServiceArticleMetadataRepository;
import com.hyrrapp.modules.support.selfservice.portal.repository.SelfServiceEscalationRepository;
import com.hyrrapp.modules.support.selfservice.portal.repository.SelfServiceSessionSnapshotRepository;
import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import com.hyrrapp.modules.support.sla.dto.SlaClockStatus;
import com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Verification Suite for Module 140:
 * Support Analytics, Business Intelligence & Executive Performance Dashboards
 * Validates invariants INV-ABI-01 through INV-ABI-08.
 */
@ExtendWith(MockitoExtension.class)
public class Module140SupportAnalyticsBiExecutiveDashboardsTest {

    @Mock private SupportTicketService ticketService;
    @Mock private TicketSlaClockService slaClockService;
    @Mock private EscalationExecutionService escalationService;
    @Mock private CustomerExperienceAnalyticsService customerExperienceService;
    @Mock private SelfServiceSessionSnapshotRepository selfServiceSessionRepository;
    @Mock private SelfServiceEscalationRepository selfServiceEscalationRepository;
    @Mock private SelfServiceArticleMetadataRepository selfServiceArticleMetadataRepository;
    @Mock private OmnichannelMessageRepository omnichannelMessageRepository;
    @Mock private OmnichannelHandoffRepository omnichannelHandoffRepository;
    @Mock private AutomationExecutionRepository automationExecutionRepository;
    @Mock private AutomationEscalationRecordRepository automationEscalationRecordRepository;
    @Mock private SupportBiExportJobRepository exportJobRepository;
    @Mock private SupportBiAuditLedgerRepository auditLedgerRepository;

    private SupportBiExecutiveAnalyticsServiceImpl biService;

    private UserPrincipal platformAdmin;
    private UserPrincipal companyAOwner;
    private UserPrincipal supportAgent101;
    private UserPrincipal candidateUser;

    @BeforeEach
    void setUp() {
        biService = new SupportBiExecutiveAnalyticsServiceImpl(
                ticketService,
                slaClockService,
                escalationService,
                customerExperienceService,
                selfServiceSessionRepository,
                selfServiceEscalationRepository,
                selfServiceArticleMetadataRepository,
                omnichannelMessageRepository,
                omnichannelHandoffRepository,
                automationExecutionRepository,
                automationEscalationRecordRepository,
                exportJobRepository,
                auditLedgerRepository,
                new ObjectMapper()
        );

        platformAdmin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        companyAOwner = UserPrincipal.builder()
                .id(20L)
                .email("owner@companya.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();

        supportAgent101 = UserPrincipal.builder()
                .id(101L)
                .email("agent101@companya.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        candidateUser = UserPrincipal.builder()
                .id(999L)
                .email("candidate@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();
    }

    @Test
    @DisplayName("INV-ABI-01: Enforces role-specific dashboard access, agent-level scoping, and cross-tenant isolation")
    void testRoleSpecificScopingAndCrossTenantIsolation_INV_ABI_01() {
        Instant now = Instant.now();
        TicketDto compATicketAgent101 = TicketDto.builder()
                .id(1L).publicReference("HIRR-A101").companyId("COMP-A")
                .assignedAgentId(101L).assignedAgentName("Agent 101")
                .status("OPEN").priority("HIGH").createdAt(now.minus(2, ChronoUnit.HOURS))
                .build();
        TicketDto compATicketAgent202 = TicketDto.builder()
                .id(2L).publicReference("HIRR-A202").companyId("COMP-A")
                .assignedAgentId(202L).assignedAgentName("Agent 202")
                .status("OPEN").priority("MEDIUM").createdAt(now.minus(3, ChronoUnit.HOURS))
                .build();
        TicketDto compBTicket = TicketDto.builder()
                .id(3L).publicReference("HIRR-B999").companyId("COMP-B")
                .assignedAgentId(303L).assignedAgentName("Agent 303")
                .status("OPEN").priority("CRITICAL").createdAt(now.minus(1, ChronoUnit.HOURS))
                .build();

        when(ticketService.getAllTickets()).thenReturn(List.of(compATicketAgent101, compATicketAgent202, compBTicket));

        // 1. Company A Owner sees both COMP-A tickets (2), never COMP-B
        BiAnalyticsFilterRequest compFilter = BiAnalyticsFilterRequest.builder()
                .dashboardRole("COMPANY_OWNER_ADMIN")
                .preset("LAST_7_DAYS")
                .build();
        RoleSpecificDashboardDto compDashboard = biService.getDashboard(compFilter, companyAOwner, "COMP-A");
        assertEquals("COMP-A", compDashboard.getEffectiveCompanyScope());
        assertEquals(2L, compDashboard.getBacklogAging().getTotalUnresolvedBacklog());

        // 2. Company A Owner attempting to query COMP-B is blocked with AccessDeniedException
        BiAnalyticsFilterRequest crossTenantFilter = BiAnalyticsFilterRequest.builder()
                .dashboardRole("COMPANY_OWNER_ADMIN")
                .companyId("COMP-B")
                .build();
        assertThrows(AccessDeniedException.class,
                () -> biService.getDashboard(crossTenantFilter, companyAOwner, "COMP-A"));

        // 3. Support Agent 101 viewing AGENT dashboard sees only their own assigned ticket (1)
        BiAnalyticsFilterRequest agentFilter = BiAnalyticsFilterRequest.builder()
                .dashboardRole("AGENT")
                .preset("LAST_7_DAYS")
                .build();
        RoleSpecificDashboardDto agentDashboard = biService.getDashboard(agentFilter, supportAgent101, "COMP-A");
        assertEquals(101L, agentDashboard.getAgentScopeUserId());
        assertEquals(1L, agentDashboard.getBacklogAging().getTotalUnresolvedBacklog());

        // 4. Support Agent 101 attempting to spy on Agent 202 or access PLATFORM_ADMIN is blocked
        BiAnalyticsFilterRequest spyFilter = BiAnalyticsFilterRequest.builder()
                .dashboardRole("AGENT")
                .agentId(202L)
                .build();
        assertThrows(AccessDeniedException.class,
                () -> biService.getDashboard(spyFilter, supportAgent101, "COMP-A"));

        BiAnalyticsFilterRequest platformEscalationFilter = BiAnalyticsFilterRequest.builder()
                .dashboardRole("PLATFORM_ADMIN")
                .build();
        assertThrows(AccessDeniedException.class,
                () -> biService.getDashboard(platformEscalationFilter, supportAgent101, "COMP-A"));

        // 5. Candidate role is blocked completely
        assertThrows(AccessDeniedException.class,
                () -> biService.getDashboard(agentFilter, candidateUser, "COMP-A"));
    }

    @Test
    @DisplayName("INV-ABI-02: Never fabricates 100% SLA compliance or CSAT when eligible sample size is zero")
    void testHonestZeroDenominatorSlaAndCsatSemantics_INV_ABI_02() {
        Instant now = Instant.now();
        // Ticket is explicitly marked SLA_EXEMPT, so eligible SLA count is 0
        TicketDto exemptTicket = TicketDto.builder()
                .id(10L).publicReference("HIRR-EXEMPT-1").companyId("COMP-A")
                .status("OPEN").priority("LOW")
                .tags(List.of("SLA_EXEMPT"))
                .createdAt(now.minus(1, ChronoUnit.HOURS))
                .build();

        when(ticketService.getAllTickets()).thenReturn(List.of(exemptTicket));

        BiAnalyticsFilterRequest filter = BiAnalyticsFilterRequest.builder()
                .dashboardRole("COMPANY_OWNER_ADMIN")
                .preset("LAST_7_DAYS")
                .build();

        BiSlaAndResponseAnalyticsDto slaDto = biService.getSlaAndResponseAnalytics(filter, companyAOwner, "COMP-A");

        assertEquals(0L, slaDto.getSlaEligibleCount());
        assertEquals(1L, slaDto.getSlaExemptOrNoPolicyCount());
        assertNull(slaDto.getSlaComplianceRatePercent(), "SLA compliance rate must be null when eligible count is 0");
        assertEquals("UNAVAILABLE_NO_ELIGIBLE_RECORDS", slaDto.getSlaDataStatus());

        assertEquals(0L, slaDto.getCsatResponseCount());
        assertNull(slaDto.getAvgCsatScore(), "CSAT average must be null when no survey responses exist");
        assertEquals("UNAVAILABLE_NO_ELIGIBLE_RECORDS", slaDto.getCsatDataStatus());
    }

    @Test
    @DisplayName("INV-ABI-03 & INV-ABI-04: Excludes automated acknowledgments from first-response time and quarantines impossible resolution timestamps")
    void testFirstResponseExcludesAutomatedAckAndQuarantinesImpossibleTimestamps_INV_ABI_03_04() {
        Instant baseCreated = Instant.now().minus(5, ChronoUnit.HOURS);

        // Ticket 1: Valid resolved ticket with an automated ack at +1m and human agent response at +30m, resolved at +90m
        TicketDto validTicket = TicketDto.builder()
                .id(21L).publicReference("HIRR-VALID-1").companyId("COMP-A")
                .status("RESOLVED").priority("HIGH")
                .createdAt(baseCreated)
                .resolvedAt(baseCreated.plus(90, ChronoUnit.MINUTES))
                .tags(List.of("CSAT:5", "REOPENED"))
                .build();

        // Ticket 2: Corrupted/impossible resolution timestamp where resolvedAt is BEFORE createdAt
        TicketDto corruptedTicket = TicketDto.builder()
                .id(22L).publicReference("HIRR-CORRUPT-2").companyId("COMP-A")
                .status("RESOLVED").priority("HIGH")
                .createdAt(baseCreated)
                .resolvedAt(baseCreated.minus(45, ChronoUnit.MINUTES))
                .build();

        when(ticketService.getAllTickets()).thenReturn(List.of(validTicket, corruptedTicket));

        OmnichannelMessageEntity autoAck = OmnichannelMessageEntity.builder()
                .messageId("MSG-AUTO-1").ticketReference("HIRR-VALID-1").companyId("COMP-A")
                .direction("OUTBOUND").visibility("PUBLIC").senderRole("AUTOMATED")
                .createdAt(baseCreated.plus(1, ChronoUnit.MINUTES))
                .build();

        OmnichannelMessageEntity internalNote = OmnichannelMessageEntity.builder()
                .messageId("MSG-INT-1").ticketReference("HIRR-VALID-1").companyId("COMP-A")
                .direction("OUTBOUND").visibility("INTERNAL").senderRole("SUPPORT_AGENT")
                .createdAt(baseCreated.plus(5, ChronoUnit.MINUTES))
                .build();

        OmnichannelMessageEntity humanReply = OmnichannelMessageEntity.builder()
                .messageId("MSG-HUMAN-1").ticketReference("HIRR-VALID-1").companyId("COMP-A")
                .direction("OUTBOUND").visibility("PUBLIC").senderRole("SUPPORT_AGENT")
                .createdAt(baseCreated.plus(30, ChronoUnit.MINUTES))
                .build();

        when(omnichannelMessageRepository.findByTicketReferenceOrderByCreatedAtAsc("HIRR-VALID-1"))
                .thenReturn(List.of(autoAck, internalNote, humanReply));
        when(omnichannelMessageRepository.findByTicketReferenceOrderByCreatedAtAsc("HIRR-CORRUPT-2"))
                .thenReturn(Collections.emptyList());

        when(slaClockService.getTicketClocks("HIRR-VALID-1")).thenReturn(List.of(
                TicketSlaClockDto.builder()
                        .id("CLK-1").ticketReference("HIRR-VALID-1")
                        .clockState(SlaClockState.PAUSED)
                        .slaStatus(SlaClockStatus.WITHIN_SLA)
                        .build()
        ));

        BiAnalyticsFilterRequest filter = BiAnalyticsFilterRequest.builder()
                .dashboardRole("COMPANY_OWNER_ADMIN")
                .preset("LAST_7_DAYS")
                .build();

        BiSlaAndResponseAnalyticsDto res = biService.getSlaAndResponseAnalytics(filter, companyAOwner, "COMP-A");

        // Automated ack at +1m and internal note at +5m must be ignored; human reply at +30m is used
        assertEquals(1L, res.getExcludedAutomatedAckCount());
        assertEquals(1L, res.getFirstResponseSampleSize());
        assertEquals(30.0, res.getAvgFirstResponseMinutes());

        // Corrupted ticket with resolvedAt < createdAt must be quarantined and excluded from resolution average
        assertEquals(1L, res.getExcludedImpossibleTimestampCount());
        assertEquals(1L, res.getResolutionSampleSize());
        assertEquals(90.0, res.getAvgResolutionMinutes());
        assertEquals(1L, res.getSlaPausedCount());
    }

    @Test
    @DisplayName("INV-ABI-05 & INV-ABI-06: Computes 5-bucket backlog aging, deduplicates tickets, and aggregates Modules 137, 138 & 139")
    void testFiveBucketBacklogAgingAndCrossModuleEffectiveness_INV_ABI_05_06() {
        Instant now = Instant.now();

        TicketDto tUnder4h = TicketDto.builder().id(1L).publicReference("HIRR-1").companyId("COMP-A").status("OPEN").createdAt(now.minus(2, ChronoUnit.HOURS)).build();
        TicketDto tUnder4hDuplicate = TicketDto.builder().id(1L).publicReference("HIRR-1").companyId("COMP-A").status("OPEN").createdAt(now.minus(2, ChronoUnit.HOURS)).build();
        TicketDto t4To24h = TicketDto.builder().id(2L).publicReference("HIRR-2").companyId("COMP-A").status("IN_PROGRESS").createdAt(now.minus(10, ChronoUnit.HOURS)).build();
        TicketDto t1To3d = TicketDto.builder().id(3L).publicReference("HIRR-3").companyId("COMP-A").status("PENDING").createdAt(now.minus(48, ChronoUnit.HOURS)).build();
        TicketDto t4To7d = TicketDto.builder().id(4L).publicReference("HIRR-4").companyId("COMP-A").status("WAITING").createdAt(now.minus(120, ChronoUnit.HOURS)).build();
        TicketDto tOver7d = TicketDto.builder().id(5L).publicReference("HIRR-5").companyId("COMP-A").status("OPEN").createdAt(now.minus(200, ChronoUnit.HOURS)).build();

        when(ticketService.getAllTickets()).thenReturn(List.of(
                tUnder4h, tUnder4hDuplicate, t4To24h, t1To3d, t4To7d, tOver7d));

        // Module 137 mocks
        when(selfServiceSessionRepository.findAll()).thenReturn(List.of(
                SelfServiceSessionSnapshotEntity.builder().sessionId("SS-1").flowId("FL-1").createdAt(now.minus(1, ChronoUnit.DAYS)).build(),
                SelfServiceSessionSnapshotEntity.builder().sessionId("SS-2").flowId("FL-1").createdAt(now.minus(1, ChronoUnit.DAYS)).build(),
                SelfServiceSessionSnapshotEntity.builder().sessionId("SS-3").flowId("FL-2").createdAt(now.minus(1, ChronoUnit.DAYS)).build(),
                SelfServiceSessionSnapshotEntity.builder().sessionId("SS-4").flowId("FL-2").createdAt(now.minus(1, ChronoUnit.DAYS)).build()
        ));
        when(selfServiceEscalationRepository.findByCompanyIdOrderByCreatedAtDesc("COMP-A")).thenReturn(List.of(
                SelfServiceEscalationEntity.builder().escalationId("ESC-1").companyId("COMP-A").userConfirmedOutcome("UNRESOLVED").createdAt(now.minus(1, ChronoUnit.DAYS)).build()
        ));
        when(selfServiceArticleMetadataRepository.findByNextReviewDueAtBefore(any())).thenReturn(List.of(
                SelfServiceArticleMetadataEntity.builder().articleId("KB-101").build()
        ));

        // Module 138 mocks
        when(omnichannelMessageRepository.findAll()).thenReturn(List.of(
                OmnichannelMessageEntity.builder().messageId("M-1").companyId("COMP-A").channelId("EMAIL").direction("INBOUND").deliveryStatus("DELIVERED").createdAt(now.minus(2, ChronoUnit.HOURS)).build(),
                OmnichannelMessageEntity.builder().messageId("M-2").companyId("COMP-A").channelId("EMAIL").direction("OUTBOUND").deliveryStatus("DELIVERED").createdAt(now.minus(1, ChronoUnit.HOURS)).build(),
                OmnichannelMessageEntity.builder().messageId("M-3").companyId("COMP-A").channelId("LIVE_CHAT").direction("OUTBOUND").deliveryStatus("FAILED").reconciliationRequired(true).createdAt(now.minus(1, ChronoUnit.HOURS)).build()
        ));
        when(omnichannelHandoffRepository.findAll()).thenReturn(List.of(
                OmnichannelHandoffEntity.builder().handoffId("H-1").companyId("COMP-A").identityVerified(true).consentVerified(true).createdAt(now.minus(1, ChronoUnit.HOURS)).build()
        ));

        // Module 139 mocks
        LocalDateTime utcTwoHoursAgo = LocalDateTime.ofInstant(now.minus(2, ChronoUnit.HOURS), java.time.ZoneOffset.UTC);
        LocalDateTime utcOneHourAgo = LocalDateTime.ofInstant(now.minus(1, ChronoUnit.HOURS), java.time.ZoneOffset.UTC);
        when(automationExecutionRepository.findAll()).thenReturn(List.of(
                AutomationExecutionEntity.builder().executionId("EX-1").companyId("COMP-A").executionMode("AUTOMATIC").overallOutcome("COMPLETED").retryCount(0).startTime(utcTwoHoursAgo).build(),
                AutomationExecutionEntity.builder().executionId("EX-2").companyId("COMP-A").executionMode("AUTOMATIC").overallOutcome("COMPLETED_WITH_ERRORS").retryCount(1).startTime(utcOneHourAgo).build(),
                AutomationExecutionEntity.builder().executionId("EX-DRY").companyId("COMP-A").executionMode("DRY_RUN").overallOutcome("DRY_RUN_COMPLETED").startTime(utcOneHourAgo).build()
        ));
        when(automationEscalationRecordRepository.findByCompanyIdOrderByCreatedAtDesc("COMP-A")).thenReturn(List.of(
                AutomationEscalationRecordEntity.builder().escalationRecordId("AER-1").companyId("COMP-A").build()
        ));

        BiAnalyticsFilterRequest filter = BiAnalyticsFilterRequest.builder()
                .dashboardRole("COMPANY_OWNER_ADMIN")
                .preset("LAST_7_DAYS")
                .build();

        BiBacklogAgingDto aging = biService.getBacklogAgingAnalytics(filter, companyAOwner, "COMP-A");
        assertEquals(5L, aging.getTotalUnresolvedBacklog(), "Duplicate HIRR-1 must be deduplicated");
        assertEquals(1L, aging.getUnder4HoursCount());
        assertEquals(1L, aging.getHours4To24Count());
        assertEquals(1L, aging.getDays1To3Count());
        assertEquals(1L, aging.getDays4To7Count());
        assertEquals(1L, aging.getOver7DaysCount());

        CrossModuleEffectivenessDto cross = biService.getCrossModuleEffectiveness(filter, companyAOwner, "COMP-A");
        // Module 137 assertions: 4 sessions, 1 escalated -> 3 confirmed self-service resolutions (75%)
        assertEquals(4L, cross.getTotalTroubleshootingSessions());
        assertEquals(3L, cross.getConfirmedSelfServiceResolutions());
        assertEquals(1L, cross.getEscalatedToTicketCount());
        assertEquals(75.0, cross.getSelfServiceResolutionRatePercent());
        assertEquals(1L, cross.getOverdueArticleReviewCount());

        // Module 138 assertions: 3 messages (1 inbound, 2 outbound: 1 delivered, 1 failed with reconciliation)
        assertEquals(3L, cross.getTotalOmnichannelMessages());
        assertEquals(1L, cross.getInboundMessages());
        assertEquals(2L, cross.getOutboundMessages());
        assertEquals(50.0, cross.getOutboundDeliverySuccessRatePercent());
        assertEquals(1L, cross.getReconciliationRequiredCount());
        assertEquals(100.0, cross.getVerifiedHandoffContinuityRatePercent());

        // Module 139 assertions: 2 live executions (DRY_RUN excluded), 1 COMPLETED (50%), 1 retried, 1 rule escalation
        assertEquals(2L, cross.getTotalLiveAutomationExecutions());
        assertEquals(1L, cross.getCompletedAutomationExecutions());
        assertEquals(1L, cross.getPartialFailureExecutions());
        assertEquals(50.0, cross.getAutomationSuccessRatePercent());
        assertEquals(1L, cross.getRetriedExecutionCount());
        assertEquals(1L, cross.getRuleTriggeredEscalationCount());
    }

    @Test
    @DisplayName("INV-ABI-07 & INV-ABI-08: Enforces date window bounds, tenant-isolated cache keys, and formula-safe idempotent CSV exports")
    void testDateValidationCacheIsolationAndFormulaSafeIdempotentExports_INV_ABI_07_08() {
        // 1. Reject date range > 366 days or startDate > endDate
        BiAnalyticsFilterRequest invertedRange = BiAnalyticsFilterRequest.builder()
                .startDate("2026-10-15")
                .endDate("2026-10-01")
                .build();
        assertThrows(BadRequestException.class, invertedRange::resolveTimeWindows);

        BiAnalyticsFilterRequest excessiveRange = BiAnalyticsFilterRequest.builder()
                .startDate("2024-01-01")
                .endDate("2026-06-01")
                .build();
        assertThrows(BadRequestException.class, excessiveRange::resolveTimeWindows);

        // 2. Tenant-isolated cache hit verification
        Instant now = Instant.now();
        TicketDto maliciousTicket = TicketDto.builder()
                .id(77L)
                .publicReference("HIRR-INJ-77")
                .companyId("COMP-A")
                .status("OPEN")
                .priority("HIGH")
                .categoryName("=CMD|' /C calc'!A0")
                .assignedQueueName("+SUM(1,2)")
                .assignedAgentName("@IMPORTXML()")
                .description("SENSITIVE_RAW_CUSTOMER_MESSAGE_BODY_MUST_NEVER_BE_EXPORTED")
                .createdAt(now.minus(1, ChronoUnit.HOURS))
                .build();

        when(ticketService.getAllTickets()).thenReturn(List.of(maliciousTicket));

        BiAnalyticsFilterRequest filter = BiAnalyticsFilterRequest.builder()
                .dashboardRole("COMPANY_OWNER_ADMIN")
                .preset("LAST_7_DAYS")
                .build();

        RoleSpecificDashboardDto firstLoad = biService.getDashboard(filter, companyAOwner, "COMP-A");
        assertFalse(firstLoad.isCacheHit());
        assertTrue(firstLoad.getCacheKey().contains("SCOPE=COMP-A"));

        RoleSpecificDashboardDto secondLoad = biService.getDashboard(filter, companyAOwner, "COMP-A");
        assertTrue(secondLoad.isCacheHit(), "Repeated query within TTL for same tenant must hit tenant-scoped cache");

        // 3. CSV Formula Injection Sanitization & Idempotent Export Deduplication
        Map<String, SupportBiExportJobEntity> savedJobs = new HashMap<>();
        when(exportJobRepository.save(any(SupportBiExportJobEntity.class))).thenAnswer(inv -> {
            SupportBiExportJobEntity e = inv.getArgument(0);
            savedJobs.put(e.getIdempotencyKey(), e);
            return e;
        });
        when(exportJobRepository.findByIdempotencyKey("EXP-IDEMP-01")).thenAnswer(inv ->
                Optional.ofNullable(savedJobs.get("EXP-IDEMP-01")));

        BiExportRequestDto exportReq = BiExportRequestDto.builder()
                .idempotencyKey("EXP-IDEMP-01")
                .dashboardRole("COMPANY_OWNER_ADMIN")
                .reportType("EXECUTIVE_SUMMARY")
                .exportFormat("CSV")
                .filter(filter)
                .build();

        BiExportRequestDto.BiExportResponseDto exportRes1 = biService.exportAnalyticsReport(exportReq, companyAOwner, "COMP-A");
        assertFalse(exportRes1.isDeduplicated());
        assertEquals(3, exportRes1.getSanitizedFormulaCells(), "All 3 formula-prefixed cells (=, +, @) must be neutralized");
        assertTrue(exportRes1.getContent().contains("'=CMD|"), "Formula cell starting with = must be prefixed with single quote");
        assertTrue(exportRes1.getContent().contains("'+SUM(1,2)"), "Formula cell starting with + must be prefixed with single quote");
        assertTrue(exportRes1.getContent().contains("'@IMPORTXML()"), "Formula cell starting with @ must be prefixed with single quote");
        assertFalse(exportRes1.getContent().contains("SENSITIVE_RAW_CUSTOMER_MESSAGE_BODY"),
                "Raw customer message body must never appear in analytics export");

        // Second submission with same idempotencyKey returns deduplicated job
        BiExportRequestDto.BiExportResponseDto exportRes2 = biService.exportAnalyticsReport(exportReq, companyAOwner, "COMP-A");
        assertTrue(exportRes2.isDeduplicated());
        assertEquals(exportRes1.getExportJobId(), exportRes2.getExportJobId());
    }
}

