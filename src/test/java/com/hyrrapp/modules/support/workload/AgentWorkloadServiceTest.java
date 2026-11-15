package com.hyrrapp.modules.support.workload;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.dto.*;
import com.hyrrapp.modules.support.workload.service.impl.AgentAvailabilityServiceImpl;
import com.hyrrapp.modules.support.workload.service.impl.AgentSkillServiceImpl;
import com.hyrrapp.modules.support.workload.service.impl.AgentWorkloadServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class AgentWorkloadServiceTest {

    private ObjectMapper objectMapper;
    private AgentAvailabilityServiceImpl availabilityService;
    private AgentSkillServiceImpl skillService;
    private SupportTicketService supportTicketService;
    private SupportQueueService supportQueueService;
    private AgentWorkloadServiceImpl workloadService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        supportTicketService = Mockito.mock(SupportTicketService.class);
        supportQueueService = Mockito.mock(SupportQueueService.class);

        availabilityService = new AgentAvailabilityServiceImpl(objectMapper, supportTicketService);
        availabilityService.init();

        skillService = new AgentSkillServiceImpl(objectMapper);
        skillService.init();

        workloadService = new AgentWorkloadServiceImpl(
                availabilityService, skillService, supportTicketService, supportQueueService, objectMapper);
        workloadService.init();
    }

    @Test
    @DisplayName("Calculates real-time active workload and breakdown by status and priority")
    void testGetAgentWorkloadMetrics() {
        TicketDto t1 = TicketDto.builder().id(1L).assignedAgentId(101L).status("OPEN").priority("HIGH").build();
        TicketDto t2 = TicketDto.builder().id(2L).assignedAgentId(101L).status("IN_PROGRESS").priority("URGENT").build();
        TicketDto t3 = TicketDto.builder().id(3L).assignedAgentId(101L).status("CLOSED").priority("LOW").build(); // closed, ignored

        when(supportTicketService.getAllTickets()).thenReturn(List.of(t1, t2, t3));

        AgentWorkloadDto workload = workloadService.getAgentWorkload(101L);
        assertNotNull(workload);
        assertEquals(2, workload.getActiveTicketCount());
        assertEquals(3, workload.getRemainingCapacity());
        assertEquals(40.0, workload.getUtilizationPercent());
        assertEquals(1, workload.getStatusBreakdown().get("OPEN"));
        assertEquals(1, workload.getStatusBreakdown().get("IN_PROGRESS"));
        assertEquals(1, workload.getPriorityBreakdown().get("HIGH"));
        assertEquals(1, workload.getPriorityBreakdown().get("URGENT"));
    }

    @Test
    @DisplayName("Aggregates team workload summary across all support personnel")
    void testGetTeamWorkloadSummary() {
        TicketDto t1 = TicketDto.builder().id(1L).assignedAgentId(101L).status("OPEN").build();
        TicketDto t2 = TicketDto.builder().id(2L).assignedAgentId(102L).status("OPEN").build();
        TicketDto t3 = TicketDto.builder().id(3L).assignedAgentId(103L).status("OPEN").build();

        when(supportTicketService.getAllTickets()).thenReturn(List.of(t1, t2, t3));

        TeamWorkloadSummaryDto summary = workloadService.getTeamWorkloadSummary("GLOBAL");
        assertNotNull(summary);
        assertTrue(summary.getTotalAgents() >= 5);
        assertEquals(3, summary.getTotalAssignedActiveTickets());
        assertTrue(summary.getTeamUtilizationPercent() > 0.0);
    }

    @Test
    @DisplayName("Recommends qualified agent matching ticket skill requirements with capacity")
    void testAssignmentRecommendationsWithSkillMatching() {
        // Ticket requires Billing skills
        TicketDto billingTicket = TicketDto.builder()
                .id(999L)
                .publicReference("HIRR-BILL-001")
                .subject("Payment invoice Stripe dispute")
                .categoryName("Billing, Invoicing & Tax")
                .assignedQueueId("QUEUE-GENERAL-INTAKE")
                .priority("HIGH")
                .companyId(null)
                .build();

        when(supportTicketService.findTicketByReference("HIRR-BILL-001")).thenReturn(Optional.of(billingTicket));
        when(supportTicketService.getAllTickets()).thenReturn(List.of());

        AssignmentRecommendationDto rec = workloadService.getAssignmentRecommendations("HIRR-BILL-001");
        assertNotNull(rec);
        assertNotNull(rec.getRecommendedAgent());

        // Sarah (101) has verified expert billing skills and is in QUEUE-GENERAL-INTAKE with full capacity
        assertEquals(101L, rec.getRecommendedAgent().getAgentUserId());
        assertTrue(rec.getRecommendedAgent().getSuitabilityScore() >= 80);
        assertTrue(rec.getRecommendedAgent().isHasMatchingSkills());
        assertTrue(rec.getRecommendationReason().contains("Sarah Agent"));
    }

    @Test
    @DisplayName("Deprioritizes or marks ineligible agents who are AWAY or OFFLINE")
    void testOfflineAgentsIneligibleForRecommendation() {
        // Change Sarah to OFFLINE
        availabilityService.updateMyAvailability(101L, new UpdateAvailabilityRequest("OFFLINE", "Shift ended"));

        TicketDto generalTicket = TicketDto.builder()
                .id(888L)
                .publicReference("HIRR-GEN-001")
                .subject("General account question")
                .categoryName("General Intake")
                .assignedQueueId("QUEUE-GENERAL-INTAKE")
                .priority("NORMAL")
                .build();

        when(supportTicketService.findTicketByReference("HIRR-GEN-001")).thenReturn(Optional.of(generalTicket));
        when(supportTicketService.getAllTickets()).thenReturn(List.of());

        AssignmentRecommendationDto rec = workloadService.getAssignmentRecommendations("HIRR-GEN-001");
        assertNotNull(rec);
        // Recommended agent must NOT be Sarah since she is OFFLINE
        assertNotEquals(101L, rec.getRecommendedAgent().getAgentUserId());

        AgentCandidateDto sarahCandidate = rec.getCandidateAgents().stream()
                .filter(c -> c.getAgentUserId().equals(101L))
                .findFirst()
                .orElse(null);
        assertNotNull(sarahCandidate);
        assertFalse(sarahCandidate.isEligible());
    }

    @Test
    @DisplayName("Enforces tenant isolation: Acme-dedicated agent Elena not recommended for non-Acme ticket")
    void testTenantScopeIsolationInRecommendations() {
        TicketDto otherCompanyTicket = TicketDto.builder()
                .id(777L)
                .publicReference("HIRR-CORP-001")
                .subject("Enterprise widget malfunction")
                .companyId("COMP-BETA-CORP")
                .assignedQueueId("QUEUE-ENTERPRISE-ACME")
                .build();

        when(supportTicketService.findTicketByReference("HIRR-CORP-001")).thenReturn(Optional.of(otherCompanyTicket));
        when(supportTicketService.getAllTickets()).thenReturn(List.of());

        AssignmentRecommendationDto rec = workloadService.getAssignmentRecommendations("HIRR-CORP-001");

        // Agent Elena (105) has companyScope COMP-ACME-CORP, so she should be ineligible for COMP-BETA-CORP
        AgentCandidateDto elena = rec.getCandidateAgents().stream()
                .filter(c -> c.getAgentUserId().equals(105L))
                .findFirst()
                .orElse(null);
        assertNotNull(elena);
        assertFalse(elena.isEligible());
        assertTrue(elena.getScoreExplanation().contains("Tenant scope restriction"));
    }
}

