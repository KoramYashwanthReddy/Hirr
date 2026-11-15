package com.hyrrapp.modules.support.selfservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.selfservice.dto.*;
import com.hyrrapp.modules.support.selfservice.entity.SupportTroubleshootingFlowEntity;
import com.hyrrapp.modules.support.selfservice.entity.SupportTroubleshootingSessionEntity;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingFlowRepository;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingSessionRepository;
import com.hyrrapp.modules.support.selfservice.service.impl.TroubleshootingServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TroubleshootingServiceTest {

    @Mock
    private SupportTroubleshootingFlowRepository flowRepository;

    @Mock
    private SupportTroubleshootingSessionRepository sessionRepository;

    @Mock
    private SupportKnowledgeArticleRepository articleRepository;

    @Mock
    private SupportTicketService ticketService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @InjectMocks
    private TroubleshootingServiceImpl troubleshootingService;

    private UserPrincipal regularUser;
    private UserPrincipal supportAgent;
    private SupportTroubleshootingFlowEntity publishedFlow;
    private SupportTroubleshootingFlowEntity draftFlow;
    private List<TroubleshootingNodeDto> sampleNodes;

    @BeforeEach
    void setUp() throws Exception {
        regularUser = UserPrincipal.builder()
                .id(10L)
                .email("user@hirrapp.com")
                .firstName("John")
                .lastName("Doe")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        supportAgent = UserPrincipal.builder()
                .id(20L)
                .email("agent@hirrapp.com")
                .firstName("Agent")
                .lastName("Smith")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        sampleNodes = List.of(
                TroubleshootingNodeDto.builder()
                        .nodeId("node-start")
                        .nodeType("QUESTION")
                        .title("Login Issue Diagnosis")
                        .instructionContent("Check if you can access your email")
                        .diagnosticQuestion("Can you receive email verification?")
                        .options(List.of(
                                TroubleshootingOptionDto.builder().optionKey("yes").label("Yes, I can").targetNodeId("node-pwd-reset").build(),
                                TroubleshootingOptionDto.builder().optionKey("no").label("No, cannot access").targetNodeId("node-escalate").build()
                        ))
                        .build(),
                TroubleshootingNodeDto.builder()
                        .nodeId("node-pwd-reset")
                        .nodeType("ACTION_GUIDANCE")
                        .title("Reset Password")
                        .instructionContent("Click forgot password and reset credentials.")
                        .options(List.of(
                                TroubleshootingOptionDto.builder().optionKey("fixed").label("Password reset worked").targetNodeId("node-resolved").build(),
                                TroubleshootingOptionDto.builder().optionKey("failed").label("Still locked out").targetNodeId("node-escalate").build()
                        ))
                        .build(),
                TroubleshootingNodeDto.builder()
                        .nodeId("node-resolved")
                        .nodeType("RESOLVED")
                        .title("Resolved")
                        .instructionContent("Your issue has been resolved.")
                        .isTerminal(true)
                        .terminalOutcome("RESOLVED")
                        .build(),
                TroubleshootingNodeDto.builder()
                        .nodeId("node-escalate")
                        .nodeType("ESCALATION")
                        .title("Escalate")
                        .instructionContent("Creating support ticket.")
                        .isTerminal(true)
                        .terminalOutcome("ESCALATED")
                        .build()
        );

        String nodesJson = objectMapper.writeValueAsString(sampleNodes);

        publishedFlow = SupportTroubleshootingFlowEntity.builder()
                .id(1L)
                .flowId("FLOW-AUTH-01")
                .title("Login & 2FA Recovery")
                .description("Self-service troubleshooting for login and 2FA")
                .issueType("AUTHENTICATION")
                .applicableContext("USER_PROFILE")
                .targetRole("ALL")
                .lifecycleState("PUBLISHED")
                .entryNodeId("node-start")
                .nodesJson(nodesJson)
                .flowVersion(1)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        draftFlow = SupportTroubleshootingFlowEntity.builder()
                .id(2L)
                .flowId("FLOW-DRAFT-01")
                .title("Draft Billing Flow")
                .description("Under construction")
                .issueType("BILLING")
                .applicableContext("BILLING_WORKSPACE")
                .targetRole("ALL")
                .lifecycleState("DRAFT")
                .entryNodeId("node-start")
                .nodesJson(nodesJson)
                .flowVersion(1)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("getEligibleFlows - returns published flows matching context and target role")
    void getEligibleFlows_ReturnsPublishedFlows() {
        when(flowRepository.findEligiblePublishedFlows(eq("USER_PROFILE"), isNull())).thenReturn(List.of(publishedFlow));

        List<TroubleshootingFlowDto> results = troubleshootingService.getEligibleFlows("USER_PROFILE", null, regularUser);

        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("FLOW-AUTH-01", results.get(0).getFlowId());
        assertEquals("PUBLISHED", results.get(0).getLifecycleState());
    }

    @Test
    @DisplayName("getFlowDetail - regular user blocked from viewing DRAFT flow")
    void getFlowDetail_RegularUserBlockedFromDraft() {
        when(flowRepository.findByFlowId("FLOW-DRAFT-01")).thenReturn(Optional.of(draftFlow));

        assertThrows(ResourceNotFoundException.class, () ->
                troubleshootingService.getFlowDetail("FLOW-DRAFT-01", regularUser)
        );
    }

    @Test
    @DisplayName("startSession - successfully initiates session on published flow")
    void startSession_Success() {
        when(flowRepository.findByFlowId("FLOW-AUTH-01")).thenReturn(Optional.of(publishedFlow));
        when(sessionRepository.save(any(SupportTroubleshootingSessionEntity.class)))
                .thenAnswer(inv -> {
                    SupportTroubleshootingSessionEntity entity = inv.getArgument(0);
                    entity.setId(100L);
                    return entity;
                });

        StartTroubleshootingSessionRequest req = StartTroubleshootingSessionRequest.builder()
                .flowId("FLOW-AUTH-01")
                .build();

        TroubleshootingSessionDto session = troubleshootingService.startSession(req, regularUser, "127.0.0.1");

        assertNotNull(session);
        assertEquals("FLOW-AUTH-01", session.getFlowId());
        assertEquals("node-start", session.getCurrentNodeId());
        assertEquals("ACTIVE", session.getSessionStatus());
        assertEquals(0, session.getStepsCompleted());
        assertNotNull(session.getCurrentNode());
        assertEquals("QUESTION", session.getCurrentNode().getNodeType());
    }

    @Test
    @DisplayName("submitAnswer - rejects invalid option key")
    void submitAnswer_RejectsInvalidOptionKey() {
        SupportTroubleshootingSessionEntity sessionEntity = SupportTroubleshootingSessionEntity.builder()
                .id(100L)
                .sessionId("SESSION-123")
                .flowId("FLOW-AUTH-01")
                .flowVersion(1)
                .userId(regularUser.getId())
                .currentNodeId("node-start")
                .sessionStatus("ACTIVE")
                .stepsCompleted(0)
                .historyJson("[]")
                .build();

        when(sessionRepository.findBySessionId("SESSION-123")).thenReturn(Optional.of(sessionEntity));
        when(flowRepository.findByFlowId("FLOW-AUTH-01")).thenReturn(Optional.of(publishedFlow));

        SubmitSessionAnswerRequest invalidReq = SubmitSessionAnswerRequest.builder()
                .optionKey("invalid-option-key")
                .notes("Testing invalid key")
                .build();

        assertThrows(BadRequestException.class, () ->
                troubleshootingService.submitAnswer("SESSION-123", invalidReq, regularUser)
        );
    }

    @Test
    @DisplayName("submitAnswer - transitions to next step and records history")
    void submitAnswer_TransitionsAndRecordsHistory() {
        SupportTroubleshootingSessionEntity sessionEntity = SupportTroubleshootingSessionEntity.builder()
                .id(100L)
                .sessionId("SESSION-123")
                .flowId("FLOW-AUTH-01")
                .flowVersion(1)
                .userId(regularUser.getId())
                .currentNodeId("node-start")
                .sessionStatus("ACTIVE")
                .stepsCompleted(0)
                .historyJson("[]")
                .build();

        when(sessionRepository.findBySessionId("SESSION-123")).thenReturn(Optional.of(sessionEntity));
        when(flowRepository.findByFlowId("FLOW-AUTH-01")).thenReturn(Optional.of(publishedFlow));
        when(sessionRepository.save(any(SupportTroubleshootingSessionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        SubmitSessionAnswerRequest req = SubmitSessionAnswerRequest.builder()
                .optionKey("yes")
                .notes("User answered yes")
                .build();

        TroubleshootingSessionDto updated = troubleshootingService.submitAnswer("SESSION-123", req, regularUser);

        assertNotNull(updated);
        assertEquals("node-pwd-reset", updated.getCurrentNodeId());
        assertEquals(1, updated.getStepsCompleted());
        assertEquals("ACTIVE", updated.getSessionStatus());
        assertNotNull(updated.getCurrentNode());
        assertEquals("ACTION_GUIDANCE", updated.getCurrentNode().getNodeType());
    }

    @Test
    @DisplayName("submitAnswer - terminal node updates session to COMPLETED with RESOLVED outcome")
    void submitAnswer_TerminalNodeCompletesSession() {
        SupportTroubleshootingSessionEntity sessionEntity = SupportTroubleshootingSessionEntity.builder()
                .id(100L)
                .sessionId("SESSION-123")
                .flowId("FLOW-AUTH-01")
                .flowVersion(1)
                .userId(regularUser.getId())
                .currentNodeId("node-pwd-reset")
                .sessionStatus("ACTIVE")
                .stepsCompleted(1)
                .historyJson("[]")
                .build();

        when(sessionRepository.findBySessionId("SESSION-123")).thenReturn(Optional.of(sessionEntity));
        when(flowRepository.findByFlowId("FLOW-AUTH-01")).thenReturn(Optional.of(publishedFlow));
        when(sessionRepository.save(any(SupportTroubleshootingSessionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        SubmitSessionAnswerRequest req = SubmitSessionAnswerRequest.builder()
                .optionKey("fixed")
                .notes("Reset password worked")
                .build();

        TroubleshootingSessionDto updated = troubleshootingService.submitAnswer("SESSION-123", req, regularUser);

        assertNotNull(updated);
        assertEquals("node-resolved", updated.getCurrentNodeId());
        assertEquals(2, updated.getStepsCompleted());
        assertEquals("COMPLETED", updated.getSessionStatus());
        assertEquals("RESOLVED", updated.getFinalOutcome());
    }

    @Test
    @DisplayName("recordResolution - explicitly marks session as RESOLVED")
    void recordResolution_ConfirmedResolved() {
        SupportTroubleshootingSessionEntity sessionEntity = SupportTroubleshootingSessionEntity.builder()
                .id(100L)
                .sessionId("SESSION-123")
                .flowId("FLOW-AUTH-01")
                .flowVersion(1)
                .userId(regularUser.getId())
                .currentNodeId("node-pwd-reset")
                .sessionStatus("ACTIVE")
                .stepsCompleted(1)
                .historyJson("[]")
                .build();

        when(sessionRepository.findBySessionId("SESSION-123")).thenReturn(Optional.of(sessionEntity));
        when(flowRepository.findByFlowId("FLOW-AUTH-01")).thenReturn(Optional.of(publishedFlow));
        when(sessionRepository.save(any(SupportTroubleshootingSessionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecordResolutionRequest req = RecordResolutionRequest.builder()
                .resolved(true)
                .feedbackNotes("Instructions were clear and solved my problem")
                .build();

        TroubleshootingSessionDto resolved = troubleshootingService.recordResolution("SESSION-123", req, regularUser);

        assertNotNull(resolved);
        assertEquals("COMPLETED", resolved.getSessionStatus());
        assertEquals("RESOLVED", resolved.getFinalOutcome());
    }

    @Test
    @DisplayName("escalateToSupport - creates ticket and records ticketReference")
    void escalateToSupport_CreatesTicketSuccessfully() {
        SupportTroubleshootingSessionEntity sessionEntity = SupportTroubleshootingSessionEntity.builder()
                .id(100L)
                .sessionId("SESSION-123")
                .flowId("FLOW-AUTH-01")
                .flowVersion(1)
                .userId(regularUser.getId())
                .userEmail(regularUser.getEmail())
                .currentNodeId("node-pwd-reset")
                .sessionStatus("ACTIVE")
                .stepsCompleted(1)
                .historyJson("[]")
                .build();

        when(sessionRepository.findBySessionId("SESSION-123")).thenReturn(Optional.of(sessionEntity));
        when(flowRepository.findByFlowId("FLOW-AUTH-01")).thenReturn(Optional.of(publishedFlow));
        when(ticketService.createTicket(any(), anyLong(), anyString(), anyString(), any()))
                .thenReturn(TicketDto.builder().id(999L).publicReference("TCK-2026-999").build());
        when(sessionRepository.save(any(SupportTroubleshootingSessionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        EscalateSessionRequest req = EscalateSessionRequest.builder()
                .subject("Need agent help for login")
                .urgency("HIGH")
                .customNotes("Password reset did not work")
                .build();

        TroubleshootingSessionDto escalated = troubleshootingService.escalateToSupport("SESSION-123", req, regularUser, "127.0.0.1");

        assertNotNull(escalated);
        assertEquals("TCK-2026-999", escalated.getTicketReference());
        assertEquals("ESCALATED", escalated.getSessionStatus());
        assertEquals("ESCALATED", escalated.getFinalOutcome());
        verify(ticketService, times(1)).createTicket(any(), anyLong(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("escalateToSupport - Idempotency Guard prevents duplicate ticket creation")
    void escalateToSupport_IdempotentGuard() {
        SupportTroubleshootingSessionEntity alreadyEscalatedEntity = SupportTroubleshootingSessionEntity.builder()
                .id(100L)
                .sessionId("SESSION-123")
                .flowId("FLOW-AUTH-01")
                .flowVersion(1)
                .userId(regularUser.getId())
                .ticketReference("TCK-EXISTING-001")
                .sessionStatus("ESCALATED")
                .finalOutcome("ESCALATED")
                .historyJson("[]")
                .build();

        when(sessionRepository.findBySessionId("SESSION-123")).thenReturn(Optional.of(alreadyEscalatedEntity));
        when(flowRepository.findByFlowId("FLOW-AUTH-01")).thenReturn(Optional.of(publishedFlow));

        EscalateSessionRequest req = EscalateSessionRequest.builder()
                .subject("Retry escalation")
                .build();

        TroubleshootingSessionDto result = troubleshootingService.escalateToSupport("SESSION-123", req, regularUser, "127.0.0.1");

        assertNotNull(result);
        assertEquals("TCK-EXISTING-001", result.getTicketReference());
        verify(ticketService, never()).createTicket(any(), anyLong(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("validateFlow - detects cycle/infinite loop in flow definition")
    void validateFlow_DetectsInfiniteCycle() {
        List<TroubleshootingNodeDto> cyclicNodes = List.of(
                TroubleshootingNodeDto.builder()
                        .nodeId("node-a")
                        .nodeType("QUESTION")
                        .diagnosticQuestion("Question A")
                        .options(List.of(TroubleshootingOptionDto.builder().optionKey("opt-a").targetNodeId("node-b").build()))
                        .build(),
                TroubleshootingNodeDto.builder()
                        .nodeId("node-b")
                        .nodeType("QUESTION")
                        .diagnosticQuestion("Question B")
                        .options(List.of(TroubleshootingOptionDto.builder().optionKey("opt-b").targetNodeId("node-a").build()))
                        .build()
        );

        TroubleshootingFlowDto flowDto = TroubleshootingFlowDto.builder()
                .flowId("FLOW-CYCLE")
                .entryNodeId("node-a")
                .nodes(cyclicNodes)
                .build();

        TroubleshootingValidationResultDto valResult = troubleshootingService.validateFlowDefinition(flowDto);

        assertNotNull(valResult);
        assertFalse(valResult.isValid());
        assertTrue(valResult.getErrors().stream().anyMatch(e -> e.contains("Unintended infinite cycle detected")));
    }

    @Test
    @DisplayName("validateFlow - detects missing knowledge article reference")
    void validateFlow_DetectsNonExistentArticleReference() {
        List<TroubleshootingNodeDto> articleNodes = List.of(
                TroubleshootingNodeDto.builder()
                        .nodeId("node-art")
                        .nodeType("ARTICLE_REFERENCE")
                        .articleId("NON-EXISTENT-ART")
                        .isTerminal(true)
                        .terminalOutcome("RESOLVED")
                        .build()
        );

        TroubleshootingFlowDto flowDto = TroubleshootingFlowDto.builder()
                .flowId("FLOW-ART")
                .entryNodeId("node-art")
                .nodes(articleNodes)
                .build();

        when(articleRepository.findByArticleId("NON-EXISTENT-ART")).thenReturn(Optional.empty());

        TroubleshootingValidationResultDto valResult = troubleshootingService.validateFlowDefinition(flowDto);

        assertNotNull(valResult);
        assertFalse(valResult.isValid());
        assertTrue(valResult.getErrors().stream().anyMatch(e -> e.contains("references non-existent article")));
    }

    @Test
    @DisplayName("getDeflectionMetrics - accurately computes resolution rate")
    void getDeflectionMetrics_ComputesAccurateRate() {
        when(sessionRepository.count()).thenReturn(100L);
        when(sessionRepository.countBySessionStatus("COMPLETED")).thenReturn(70L);
        when(sessionRepository.countBySessionStatus("ESCALATED")).thenReturn(20L);
        when(sessionRepository.countByFinalOutcome("RESOLVED")).thenReturn(40L);
        when(sessionRepository.countByFinalOutcome("NOT_RESOLVED")).thenReturn(30L);
        when(sessionRepository.countBySessionStatus("ABANDONED")).thenReturn(10L);

        SupportDeflectionMetricsDto metrics = troubleshootingService.getDeflectionMetrics();

        assertNotNull(metrics);
        assertEquals(100L, metrics.getTotalSessions());
        assertEquals(90L, metrics.getCompletedSessions());
        assertEquals(40L, metrics.getConfirmedResolutions());
        assertEquals(30L, metrics.getUnresolvedSessions());
        assertEquals(20L, metrics.getEscalatedSessions());
        assertEquals(10L, metrics.getAbandonedSessions());
        assertEquals(40.0, metrics.getDeflectionRatePercentage(), 0.01);
    }
}
