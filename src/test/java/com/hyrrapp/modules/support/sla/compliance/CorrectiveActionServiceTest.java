package com.hyrrapp.modules.support.sla.compliance;

import com.hyrrapp.modules.support.sla.compliance.action.dto.*;
import com.hyrrapp.modules.support.sla.compliance.investigation.dto.BreachInvestigationDto;
import com.hyrrapp.modules.support.sla.compliance.investigation.dto.InvestigationStatus;
import com.hyrrapp.modules.support.sla.compliance.service.BreachInvestigationService;
import com.hyrrapp.modules.support.sla.compliance.service.CorrectiveActionService;
import com.hyrrapp.modules.support.sla.compliance.service.impl.CorrectiveActionServiceImpl;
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

@DisplayName("Module 50: SLA Corrective Action Service - Planning, Verification & Tracking")
class CorrectiveActionServiceTest {

    private BreachInvestigationService investigationService;
    private CorrectiveActionService correctiveActionService;

    @BeforeEach
    void setUp() {
        investigationService = Mockito.mock(BreachInvestigationService.class);

        when(investigationService.getInvestigationById(Mockito.eq("INV-101"), anyString())).thenReturn(Optional.of(
                BreachInvestigationDto.builder()
                        .id("INV-101")
                        .breachId("BREACH-101")
                        .companyId("CORP-ALPHA")
                        .status(InvestigationStatus.IN_PROGRESS)
                        .build()
        ));

        correctiveActionService = new CorrectiveActionServiceImpl(investigationService);
    }

    @Test
    @DisplayName("Should create corrective action linked to investigation")
    void testCreateCorrectiveAction() {
        CreateCorrectiveActionRequest request = CreateCorrectiveActionRequest.builder()
                .investigationId("INV-101")
                .title("Increase DB connection pool from 20 to 100")
                .description("Config tuning in application-prod.yml to prevent connection starvation")
                .category(CorrectiveActionCategory.SYSTEM_FIX)
                .priority(CorrectiveActionPriority.CRITICAL)
                .ownerUserId(501L)
                .ownerName("SRE Lead Dave")
                .supportingTeamId("TEAM-SRE")
                .supportingTeamName("Site Reliability Engineering")
                .dueDate(Instant.now().plusSeconds(3 * 86400))
                .build();

        CorrectiveActionDto action = correctiveActionService.createAction(request, 201L, "Investigator Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        assertNotNull(action);
        assertNotNull(action.getId());
        assertEquals("INV-101", action.getInvestigationId());
        assertEquals("CORP-ALPHA", action.getCompanyId());
        assertEquals(CorrectiveActionStatus.OPEN, action.getStatus());
        assertEquals(CorrectiveActionPriority.CRITICAL, action.getPriority());
        assertFalse(action.isOverdue());
    }

    @Test
    @DisplayName("Should update progress notes and record history")
    void testUpdateProgress() {
        CreateCorrectiveActionRequest request = CreateCorrectiveActionRequest.builder()
                .investigationId("INV-101")
                .title("Action Test")
                .category(CorrectiveActionCategory.PROCESS_IMPROVEMENT)
                .priority(CorrectiveActionPriority.MEDIUM)
                .ownerUserId(501L)
                .dueDate(Instant.now().plusSeconds(86400))
                .build();

        CorrectiveActionDto action = correctiveActionService.createAction(request, 201L, "Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        ActionProgressUpdateRequest progressReq = ActionProgressUpdateRequest.builder()
                .progressNotes("Config patch prepared and PR submitted")
                .newStatus(CorrectiveActionStatus.IN_PROGRESS)
                .build();

        CorrectiveActionDto updated = correctiveActionService.updateProgress(action.getId(), progressReq, 501L, "Dave", "ROLE_SUPPORT_ENGINEER", "CORP-ALPHA");

        assertEquals(CorrectiveActionStatus.IN_PROGRESS, updated.getStatus());
        assertEquals("Config patch prepared and PR submitted", updated.getProgressNotes());

        List<CorrectiveActionHistoryDto> history = correctiveActionService.getActionHistory(action.getId(), "CORP-ALPHA");
        assertEquals(2, history.size());
    }

    @Test
    @DisplayName("Should complete action with evidence and await verification")
    void testCompleteActionAwaitingVerification() {
        CreateCorrectiveActionRequest request = CreateCorrectiveActionRequest.builder()
                .investigationId("INV-101")
                .title("Deploy DB fix")
                .category(CorrectiveActionCategory.SYSTEM_FIX)
                .priority(CorrectiveActionPriority.HIGH)
                .ownerUserId(501L)
                .dueDate(Instant.now().plusSeconds(86400))
                .build();

        CorrectiveActionDto action = correctiveActionService.createAction(request, 201L, "Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        ActionCompletionRequest completeReq = ActionCompletionRequest.builder()
                .completionNotes("Merged PR #409 and deployed to prod cluster")
                .completionEvidenceReferences(List.of("pr-409", "grafana-dashboard-link"))
                .build();

        CorrectiveActionDto completed = correctiveActionService.completeAction(action.getId(), completeReq, 501L, "Dave", "ROLE_SUPPORT_ENGINEER", "CORP-ALPHA");

        assertEquals(CorrectiveActionStatus.AWAITING_VERIFICATION, completed.getStatus());
        assertNotNull(completed.getCompletedAt());
        assertEquals(2, completed.getCompletionEvidenceReferences().size());
    }

    @Test
    @DisplayName("Should verify action effective independently")
    void testIndependentVerificationEffective() {
        CreateCorrectiveActionRequest request = CreateCorrectiveActionRequest.builder()
                .investigationId("INV-101")
                .title("Deploy DB fix")
                .category(CorrectiveActionCategory.SYSTEM_FIX)
                .priority(CorrectiveActionPriority.HIGH)
                .ownerUserId(501L)
                .dueDate(Instant.now().plusSeconds(86400))
                .build();

        CorrectiveActionDto action = correctiveActionService.createAction(request, 201L, "Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        ActionVerificationRequest verifyReq = ActionVerificationRequest.builder()
                .decision(VerificationDecision.VERIFIED_EFFECTIVE)
                .notes("Observed 0 pool exhaustion events for 72 hours under peak load")
                .build();

        CorrectiveActionDto verified = correctiveActionService.verifyAction(action.getId(), verifyReq, 901L, "QA Auditor Grace", "ROLE_SUPPORT_ADMIN", "CORP-ALPHA");

        assertEquals(CorrectiveActionStatus.VERIFIED, verified.getStatus());
        assertEquals(VerificationDecision.VERIFIED_EFFECTIVE, verified.getVerificationDecision());
        assertNotNull(verified.getVerifiedAt());
        assertEquals(901L, verified.getVerifierUserId());
    }

    @Test
    @DisplayName("Failed verification should reopen corrective action")
    void testFailedVerificationReopensAction() {
        CreateCorrectiveActionRequest request = CreateCorrectiveActionRequest.builder()
                .investigationId("INV-101")
                .title("Deploy DB fix")
                .category(CorrectiveActionCategory.SYSTEM_FIX)
                .priority(CorrectiveActionPriority.HIGH)
                .ownerUserId(501L)
                .dueDate(Instant.now().plusSeconds(86400))
                .build();

        CorrectiveActionDto action = correctiveActionService.createAction(request, 201L, "Alice", "ROLE_SUPPORT_MANAGER", "CORP-ALPHA");

        ActionVerificationRequest verifyReq = ActionVerificationRequest.builder()
                .decision(VerificationDecision.VERIFICATION_FAILED)
                .notes("Connection pool exhaustion still observed at 14:00 UTC")
                .build();

        CorrectiveActionDto reopened = correctiveActionService.verifyAction(action.getId(), verifyReq, 901L, "Director Grace", "ROLE_SUPPORT_ADMIN", "CORP-ALPHA");

        assertEquals(CorrectiveActionStatus.REOPENED, reopened.getStatus());
        assertEquals(VerificationDecision.VERIFICATION_FAILED, reopened.getVerificationDecision());
    }

    @Test
    @DisplayName("Auditor Zero-Mutation Guard: Quality auditor cannot mutate actions")
    void testAuditorZeroMutationGuard() {
        CreateCorrectiveActionRequest request = CreateCorrectiveActionRequest.builder()
                .investigationId("INV-101")
                .title("Action Test")
                .category(CorrectiveActionCategory.PROCESS_IMPROVEMENT)
                .priority(CorrectiveActionPriority.MEDIUM)
                .ownerUserId(501L)
                .dueDate(Instant.now().plusSeconds(86400))
                .build();

        assertThrows(SecurityException.class, () ->
                correctiveActionService.createAction(request, 301L, "Auditor Charlie", "ROLE_SUPPORT_QUALITY_AUDITOR", "CORP-ALPHA")
        );
    }
}

