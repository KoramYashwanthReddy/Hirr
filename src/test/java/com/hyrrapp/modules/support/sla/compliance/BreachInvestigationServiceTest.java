package com.hyrrapp.modules.support.sla.compliance;

import com.hyrrapp.modules.support.sla.compliance.investigation.dto.*;
import com.hyrrapp.modules.support.sla.compliance.service.BreachInvestigationService;
import com.hyrrapp.modules.support.sla.compliance.service.impl.BreachInvestigationServiceImpl;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaBreachRecordDto;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@DisplayName("Module 50: SLA Breach Investigation Service - Workflow, Review & Audit")
class BreachInvestigationServiceTest {

    private SlaBreachDetectionService breachDetectionService;
    private SupportTicketService ticketService;
    private BreachInvestigationService investigationService;

    @BeforeEach
    void setUp() {
        breachDetectionService = Mockito.mock(SlaBreachDetectionService.class);
        ticketService = Mockito.mock(SupportTicketService.class);

        when(breachDetectionService.getBreachById("BREACH-101")).thenReturn(Optional.of(
                SlaBreachRecordDto.builder()
                        .id("BREACH-101")
                        .ticketReference("HIRR-TEST-001")
                        .status(BreachStatus.CONFIRMED)
                        .overdueMinutes(45)
                        .build()
        ));

        when(ticketService.findTicketByReference("HIRR-TEST-001")).thenReturn(Optional.of(
                TicketDto.builder()
                        .publicReference("HIRR-TEST-001")
                        .companyId("CORP-ALPHA")
                        .subject("Login failure")
                        .build()
        ));

        investigationService = new BreachInvestigationServiceImpl(breachDetectionService, ticketService);
    }

    @Test
    @DisplayName("Should create investigation and record initial history")
    void testCreateInvestigation() {
        CreateInvestigationRequest request = CreateInvestigationRequest.builder()
                .breachId("BREACH-101")
                .summary("Investigating login outage breach")
                .causeClassification(BreachCauseClassification.TECHNICAL_SYSTEM_ISSUE)
                .findings("Database connection pool exhaustion caused request timeout")
                .evidenceReferences(List.of("log-ref-101", "metrics-ref-102"))
                .build();

        BreachInvestigationDto inv = investigationService.createInvestigation(request, 201L, "Investigator Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        assertNotNull(inv);
        assertNotNull(inv.getId());
        assertEquals("BREACH-101", inv.getBreachId());
        assertEquals("HIRR-TEST-001", inv.getTicketReference());
        assertEquals("CORP-ALPHA", inv.getCompanyId());
        assertEquals(InvestigationStatus.OPEN, inv.getStatus());
        assertEquals(BreachCauseClassification.TECHNICAL_SYSTEM_ISSUE, inv.getCauseClassification());

        List<InvestigationHistoryDto> history = investigationService.getInvestigationHistory(inv.getId(), "CORP-ALPHA");
        assertEquals(1, history.size());
        assertEquals("OPENED", history.get(0).getActionType());
    }

    @Test
    @DisplayName("Should reject duplicate active investigation for the same breach")
    void testPreventDuplicateActiveInvestigation() {
        CreateInvestigationRequest req1 = CreateInvestigationRequest.builder()
                .breachId("BREACH-101")
                .summary("First investigation")
                .build();
        investigationService.createInvestigation(req1, 201L, "Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        CreateInvestigationRequest req2 = CreateInvestigationRequest.builder()
                .breachId("BREACH-101")
                .summary("Second duplicate investigation")
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                investigationService.createInvestigation(req2, 201L, "Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA")
        );
    }

    @Test
    @DisplayName("Should execute review workflow: approval completes investigation")
    void testReviewApprovalCompletesInvestigation() {
        CreateInvestigationRequest request = CreateInvestigationRequest.builder()
                .breachId("BREACH-101")
                .summary("Investigating breach")
                .build();
        BreachInvestigationDto inv = investigationService.createInvestigation(request, 201L, "Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        ReviewInvestigationRequest reviewReq = ReviewInvestigationRequest.builder()
                .decision(ReviewDecision.APPROVED)
                .notes("Root cause confirmed and corrective actions agreed")
                .build();

        BreachInvestigationDto reviewed = investigationService.reviewInvestigation(inv.getId(), reviewReq, 999L, "Director Bob", "ROLE_SUPPORT_ADMIN", "CORP-ALPHA");

        assertEquals(InvestigationStatus.COMPLETED, reviewed.getStatus());
        assertEquals(ReviewDecision.APPROVED, reviewed.getReviewDecision());
        assertNotNull(reviewed.getCompletedAt());
        assertNotNull(reviewed.getReviewedAt());
    }

    @Test
    @DisplayName("Should execute review workflow: changes requested returns to in progress")
    void testReviewChangesRequested() {
        CreateInvestigationRequest request = CreateInvestigationRequest.builder()
                .breachId("BREACH-101")
                .summary("Investigating breach")
                .build();
        BreachInvestigationDto inv = investigationService.createInvestigation(request, 201L, "Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        ReviewInvestigationRequest reviewReq = ReviewInvestigationRequest.builder()
                .decision(ReviewDecision.CHANGES_REQUESTED)
                .notes("Need additional metrics on queue wait times")
                .build();

        BreachInvestigationDto reviewed = investigationService.reviewInvestigation(inv.getId(), reviewReq, 999L, "Director Bob", "ROLE_SUPPORT_ADMIN", "CORP-ALPHA");

        assertEquals(InvestigationStatus.IN_PROGRESS, reviewed.getStatus());
        assertEquals(ReviewDecision.CHANGES_REQUESTED, reviewed.getReviewDecision());
        assertNull(reviewed.getCompletedAt());
    }

    @Test
    @DisplayName("Auditor Zero-Mutation Guard: Quality auditor cannot mutate investigations")
    void testAuditorZeroMutationGuard() {
        CreateInvestigationRequest request = CreateInvestigationRequest.builder()
                .breachId("BREACH-101")
                .summary("Investigating breach")
                .build();

        assertThrows(SecurityException.class, () ->
                investigationService.createInvestigation(request, 301L, "Auditor Charlie", "ROLE_SUPPORT_QUALITY_AUDITOR", "CORP-ALPHA")
        );
    }

    @Test
    @DisplayName("Tenant Isolation: Cross-company investigation access rejected")
    void testTenantIsolation() {
        CreateInvestigationRequest request = CreateInvestigationRequest.builder()
                .breachId("BREACH-101")
                .summary("Investigating breach")
                .build();
        BreachInvestigationDto inv = investigationService.createInvestigation(request, 201L, "Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        // Access with different tenant scope CORP-BETA
        Optional<BreachInvestigationDto> crossTenant = investigationService.getInvestigationById(inv.getId(), "CORP-BETA");
        assertTrue(crossTenant.isEmpty());
    }
}

