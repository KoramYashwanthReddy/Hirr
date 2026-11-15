package com.hyrrapp.modules.support.sla.compliance;

import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.sla.compliance.dto.*;
import com.hyrrapp.modules.support.sla.compliance.service.BreachInvestigationService;
import com.hyrrapp.modules.support.sla.compliance.service.CorrectiveActionService;
import com.hyrrapp.modules.support.sla.compliance.service.SlaComplianceAnalyticsService;
import com.hyrrapp.modules.support.sla.compliance.service.impl.SlaComplianceAnalyticsServiceImpl;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaBreachRecordDto;
import com.hyrrapp.modules.support.sla.deadline.dto.TicketSlaDeadlineDto;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.sla.deadline.service.SlaDeadlineCalculationService;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@DisplayName("Module 50: SLA Compliance Analytics Service - Formulas, Denominators & Aggregation")
class SlaComplianceAnalyticsServiceTest {

    private SlaDeadlineCalculationService deadlineService;
    private SlaBreachDetectionService breachDetectionService;
    private SupportTicketService ticketService;
    private BreachInvestigationService investigationService;
    private CorrectiveActionService correctiveActionService;
    private EscalationExecutionService escalationService;
    private SlaComplianceAnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        deadlineService = Mockito.mock(SlaDeadlineCalculationService.class);
        breachDetectionService = Mockito.mock(SlaBreachDetectionService.class);
        ticketService = Mockito.mock(SupportTicketService.class);
        investigationService = Mockito.mock(BreachInvestigationService.class);
        correctiveActionService = Mockito.mock(CorrectiveActionService.class);
        escalationService = Mockito.mock(EscalationExecutionService.class);

        analyticsService = new SlaComplianceAnalyticsServiceImpl(
                deadlineService,
                breachDetectionService,
                ticketService,
                investigationService,
                correctiveActionService,
                escalationService
        );
    }

    @Test
    @DisplayName("Should accurately calculate first-response and resolution compliance rates")
    void testAccurateComplianceCalculations() {
        Instant now = Instant.now();

        // 3 first-response deadlines: 2 MET, 1 BREACHED, 1 RUNNING (in-progress excluded)
        TicketSlaDeadlineDto fr1 = TicketSlaDeadlineDto.builder()
                .id("DL-FR-1").ticketReference("TCK-001").commitmentType(SlaCommitmentType.FIRST_RESPONSE)
                .status(DeadlineStatus.MET).createdAt(now).build();
        TicketSlaDeadlineDto fr2 = TicketSlaDeadlineDto.builder()
                .id("DL-FR-2").ticketReference("TCK-002").commitmentType(SlaCommitmentType.FIRST_RESPONSE)
                .status(DeadlineStatus.MET).createdAt(now).build();
        TicketSlaDeadlineDto fr3 = TicketSlaDeadlineDto.builder()
                .id("DL-FR-3").ticketReference("TCK-003").commitmentType(SlaCommitmentType.FIRST_RESPONSE)
                .status(DeadlineStatus.BREACHED).createdAt(now).build();
        TicketSlaDeadlineDto fr4Excluded = TicketSlaDeadlineDto.builder()
                .id("DL-FR-4").ticketReference("TCK-004").commitmentType(SlaCommitmentType.FIRST_RESPONSE)
                .status(DeadlineStatus.RUNNING).createdAt(now).build();

        // 2 resolution deadlines: 1 MET, 1 BREACHED
        TicketSlaDeadlineDto res1 = TicketSlaDeadlineDto.builder()
                .id("DL-RES-1").ticketReference("TCK-001").commitmentType(SlaCommitmentType.RESOLUTION)
                .status(DeadlineStatus.MET).createdAt(now).build();
        TicketSlaDeadlineDto res2 = TicketSlaDeadlineDto.builder()
                .id("DL-RES-2").ticketReference("TCK-003").commitmentType(SlaCommitmentType.RESOLUTION)
                .status(DeadlineStatus.BREACHED).createdAt(now).build();

        when(deadlineService.listDeadlines(isNull(), isNull(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(fr1, fr2, fr3, fr4Excluded, res1, res2));

        TicketDto t1 = TicketDto.builder().publicReference("TCK-001").priority("CRITICAL").assignedQueueId("Q-TECH").companyId("GLOBAL").build();
        TicketDto t2 = TicketDto.builder().publicReference("TCK-002").priority("HIGH").assignedQueueId("Q-TECH").companyId("GLOBAL").build();
        TicketDto t3 = TicketDto.builder().publicReference("TCK-003").priority("MEDIUM").assignedQueueId("Q-BILLING").companyId("GLOBAL").build();
        TicketDto t4 = TicketDto.builder().publicReference("TCK-004").priority("LOW").assignedQueueId("Q-TECH").companyId("GLOBAL").build();

        when(ticketService.getAllTickets()).thenReturn(List.of(t1, t2, t3, t4));

        when(breachDetectionService.listBreaches(any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(
                        SlaBreachRecordDto.builder().id("B-1").ticketReference("TCK-003").status(BreachStatus.CONFIRMED).commitmentType(SlaCommitmentType.FIRST_RESPONSE).build()
                ));

        SlaComplianceOverviewDto overview = analyticsService.getComplianceOverview("TODAY", null, null, null, "GLOBAL");

        assertNotNull(overview);
        // First Response: 2 MET / 3 Evaluated = 66.7%
        assertEquals(3, overview.getFirstResponse().getTotalEvaluated());
        assertEquals(2, overview.getFirstResponse().getMetCount());
        assertEquals(1, overview.getFirstResponse().getBreachedCount());
        assertEquals(1, overview.getFirstResponse().getExcludedInProgressCount());
        assertEquals(66.7, overview.getFirstResponse().getComplianceRate());

        // Resolution: 1 MET / 2 Evaluated = 50.0%
        assertEquals(2, overview.getResolution().getTotalEvaluated());
        assertEquals(1, overview.getResolution().getMetCount());
        assertEquals(1, overview.getResolution().getBreachedCount());
        assertEquals(50.0, overview.getResolution().getComplianceRate());

        // Overall breach rate
        assertEquals(1, overview.getBreachSummary().getTotalConfirmedBreaches());
        assertEquals(20.0, overview.getBreachSummary().getOverallBreachRate()); // 1 / 5 = 20.0%
    }

    @Test
    @DisplayName("Empty data handling should return 100% compliance and 0 breaches gracefully")
    void testEmptyDatasetHandling() {
        when(deadlineService.listDeadlines(isNull(), isNull(), any(), anyInt(), anyInt()))
                .thenReturn(Collections.emptyList());
        when(ticketService.getAllTickets()).thenReturn(Collections.emptyList());
        when(breachDetectionService.listBreaches(any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(Collections.emptyList());

        SlaComplianceOverviewDto overview = analyticsService.getComplianceOverview("TODAY", null, null, null, "GLOBAL");

        assertNotNull(overview);
        assertEquals(0, overview.getFirstResponse().getTotalEvaluated());
        assertEquals(100.0, overview.getFirstResponse().getComplianceRate());
        assertEquals(0, overview.getResolution().getTotalEvaluated());
        assertEquals(100.0, overview.getResolution().getComplianceRate());
        assertEquals(0, overview.getBreachSummary().getTotalConfirmedBreaches());
        assertEquals(0.0, overview.getBreachSummary().getOverallBreachRate());
    }

    @Test
    @DisplayName("Should generate CSV export content with accurate summary metrics")
    void testExportComplianceReport() {
        when(deadlineService.listDeadlines(isNull(), isNull(), any(), anyInt(), anyInt()))
                .thenReturn(Collections.emptyList());
        when(ticketService.getAllTickets()).thenReturn(Collections.emptyList());
        when(breachDetectionService.listBreaches(any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(Collections.emptyList());

        ComplianceExportDto export = analyticsService.exportComplianceReport(
                "LAST_30_DAYS", null, null, null, "CSV",
                101L, "Director Alice", "ROLE_SUPPORT_MANAGER", "GLOBAL"
        );

        assertNotNull(export);
        assertEquals("CSV", export.getFormat());
        assertTrue(export.getCsvContent().contains("First Response Compliance %"));
        assertTrue(export.getCsvContent().contains("Resolution Compliance %"));
    }
}

