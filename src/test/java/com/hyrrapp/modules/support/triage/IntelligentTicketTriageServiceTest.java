package com.hyrrapp.modules.support.triage;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.assignment.dto.AssignTicketRequest;
import com.hyrrapp.modules.support.assignment.dto.CurrentAssignmentDto;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.triage.dto.*;
import com.hyrrapp.modules.support.triage.entity.*;
import com.hyrrapp.modules.support.triage.repository.*;
import com.hyrrapp.modules.support.triage.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
public class IntelligentTicketTriageServiceTest {

    @Mock
    private TicketClassificationRepository classificationRepository;

    @Mock
    private TicketClassificationHistoryRepository historyRepository;

    @Mock
    private TicketDuplicateCandidateRepository duplicateCandidateRepository;

    @Mock
    private TicketRoutingRecommendationRepository routingRecommendationRepository;

    @Mock
    private TicketTriageAuditLogRepository auditLogRepository;

    @Mock
    private SupportTicketService supportTicketService;

    @Mock
    private SupportQueueService supportQueueService;

    @Mock
    private SupportAssignmentService supportAssignmentService;

    @Mock
    private SupportAuthorizationService authorizationService;

    private TicketClassificationServiceImpl82 classificationService;
    private TicketDuplicateDetectionServiceImpl duplicateDetectionService;
    private TicketRoutingRecommendationServiceImpl routingRecommendationService;
    private TicketTriageOrchestrationServiceImpl triageOrchestrationService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal agentPrincipal;
    private UserPrincipal auditorPrincipal;

    private TicketDto sourceTicket;
    private TicketDto duplicateTicket;

    @BeforeEach
    void setUp() {
        classificationService = new TicketClassificationServiceImpl82(
                classificationRepository,
                historyRepository,
                auditLogRepository,
                supportTicketService,
                null // Test fallback logic directly
        );

        duplicateDetectionService = new TicketDuplicateDetectionServiceImpl(
                duplicateCandidateRepository,
                auditLogRepository,
                supportTicketService
        );

        routingRecommendationService = new TicketRoutingRecommendationServiceImpl(
                routingRecommendationRepository,
                auditLogRepository,
                supportTicketService,
                supportQueueService,
                supportAssignmentService
        );

        triageOrchestrationService = new TicketTriageOrchestrationServiceImpl(
                classificationService,
                duplicateDetectionService,
                routingRecommendationService,
                classificationRepository,
                duplicateCandidateRepository,
                routingRecommendationRepository
        );

        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        agentPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("agent@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("auditor@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        sourceTicket = TicketDto.builder()
                .id(101L)
                .publicReference("HIRR-TK-101")
                .companyId("COMP-1")
                .subject("Payment Gateway 504 Gateway Timeout during checkout")
                .description("Customer encounters timeout when processing Stripe webhook.")
                .categoryName("Technical Support")
                .priority("P2")
                .build();

        duplicateTicket = TicketDto.builder()
                .id(102L)
                .publicReference("HIRR-TK-102")
                .companyId("COMP-1")
                .subject("Stripe webhook timeout error 504 on checkout")
                .description("Checkout experiences webhook timeout during Stripe gateway calls.")
                .categoryName("Technical Support")
                .priority("P2")
                .build();

        when(supportTicketService.findTicketByReference("HIRR-TK-101")).thenReturn(Optional.of(sourceTicket));
        when(supportTicketService.findTicketByReference("HIRR-TK-102")).thenReturn(Optional.of(duplicateTicket));
        when(supportTicketService.getAllTickets()).thenReturn(List.of(sourceTicket, duplicateTicket));

        when(classificationRepository.save(any(TicketClassificationEntity.class))).thenAnswer(i -> {
            TicketClassificationEntity e = i.getArgument(0);
            if (e.getId() == null) e.setId(10L);
            return e;
        });

        when(duplicateCandidateRepository.save(any(TicketDuplicateCandidateEntity.class))).thenAnswer(i -> {
            TicketDuplicateCandidateEntity e = i.getArgument(0);
            if (e.getId() == null) e.setId(20L);
            return e;
        });

        when(routingRecommendationRepository.save(any(TicketRoutingRecommendationEntity.class))).thenAnswer(i -> {
            TicketRoutingRecommendationEntity e = i.getArgument(0);
            if (e.getId() == null) e.setId(30L);
            return e;
        });
    }

    // =========================================================================
    // Test 1: Classification Request with Fallback
    // =========================================================================
    @Test
    @DisplayName("TRIAGE-01: Classification generates structured recommendation and persists history")
    void testRequestClassification_Success() {
        TicketClassificationResponse response = classificationService.requestClassification("HIRR-TK-101", "2", "ROLE_SUPPORT_AGENT");

        assertNotNull(response);
        assertEquals("HIRR-TK-101", response.getTicketReference());
        assertEquals("SUGGESTED", response.getStatus());
        assertEquals("RULE_BASED_FALLBACK", response.getClassificationMethod());
        assertEquals("P2", response.getSuggestedPriority());
        verify(historyRepository, times(1)).save(any());
        verify(auditLogRepository, times(1)).save(any());
    }

    // =========================================================================
    // Test 2: Review Classification (Accept & Correct)
    // =========================================================================
    @Test
    @DisplayName("TRIAGE-02: Review classification updates status to ACCEPTED or CORRECTED")
    void testReviewClassification_AcceptAndCorrect() {
        TicketClassificationEntity entity = TicketClassificationEntity.builder()
                .id(10L)
                .ticketReference("HIRR-TK-101")
                .suggestedCategoryName("Technical Support")
                .status("SUGGESTED")
                .build();

        when(classificationRepository.findById(10L)).thenReturn(Optional.of(entity));

        // 1. Accept
        ReviewClassificationRequest acceptReq = ReviewClassificationRequest.builder()
                .decision("ACCEPTED")
                .reviewNotes("Verified by lead")
                .build();

        TicketClassificationResponse res = classificationService.reviewClassification("HIRR-TK-101", 10L, acceptReq, "2", "ROLE_SUPPORT_AGENT");
        assertEquals("ACCEPTED", res.getStatus());
        assertEquals("2", res.getReviewedByUserId());

        // 2. Correct
        ReviewClassificationRequest correctReq = ReviewClassificationRequest.builder()
                .decision("CORRECTED")
                .correctedCategoryName("Billing Support")
                .reviewNotes("Issue is specifically billing related")
                .build();

        TicketClassificationResponse res2 = classificationService.reviewClassification("HIRR-TK-101", 10L, correctReq, "2", "ROLE_SUPPORT_AGENT");
        assertEquals("CORRECTED", res2.getStatus());
        assertEquals("Billing Support", res2.getSuggestedCategoryName());
    }

    // =========================================================================
    // Test 3: Duplicate Detection & Scoring
    // =========================================================================
    @Test
    @DisplayName("TRIAGE-03: Duplicate detection computes Jaccard similarity and returns candidates")
    void testDuplicateDetection_ComputesSimilarity() {
        when(supportTicketService.getAllTickets()).thenReturn(List.of(sourceTicket, duplicateTicket));

        List<TicketDuplicateCandidateResponse> candidates = duplicateDetectionService.detectDuplicates("HIRR-TK-101", "2", "ROLE_SUPPORT_AGENT");

        assertNotNull(candidates);
        assertFalse(candidates.isEmpty());
        TicketDuplicateCandidateResponse cand = candidates.get(0);
        assertEquals("HIRR-TK-102", cand.getCandidateTicketReference());
        assertTrue(cand.getSimilarityScore().compareTo(BigDecimal.valueOf(0.30)) > 0);
        assertNotNull(cand.getMatchType());
    }

    // =========================================================================
    // Test 4: Duplicate Invariant — Confirming Does NOT Auto-Close or Merge
    // =========================================================================
    @Test
    @DisplayName("TRIAGE-04: Confirming duplicate candidate sets CONFIRMED_DUPLICATE without auto-closing ticket")
    void testDuplicateReview_NoAutoCloseInvariant() {
        TicketDuplicateCandidateEntity candidate = TicketDuplicateCandidateEntity.builder()
                .id(20L)
                .sourceTicketId(101L)
                .sourceTicketReference("HIRR-TK-101")
                .candidateTicketId(102L)
                .candidateTicketReference("HIRR-TK-102")
                .similarityScore(new BigDecimal("0.8500"))
                .matchType("STRONG_DUPLICATE")
                .status("DETECTED")
                .build();

        when(duplicateCandidateRepository.findById(20L)).thenReturn(Optional.of(candidate));

        ReviewDuplicateCandidateRequest req = ReviewDuplicateCandidateRequest.builder()
                .decision("CONFIRMED_DUPLICATE")
                .reviewNotes("Identical root cause: Stripe webhook queue failure")
                .build();

        TicketDuplicateCandidateResponse response = duplicateDetectionService.reviewCandidate("HIRR-TK-101", 20L, req, "2", "ROLE_SUPPORT_AGENT");

        assertEquals("CONFIRMED_DUPLICATE", response.getStatus());
        assertEquals("2", response.getReviewedByUserId());
        // Verify SupportTicketService was NEVER invoked to transition ticket status
        verify(supportTicketService, never()).transitionTicketStatus(anyString(), any(), any(), any(), anyBoolean(), any());
    }

    // =========================================================================
    // Test 5: Routing Recommendation & Acceptance
    // =========================================================================
    @Test
    @DisplayName("TRIAGE-05: Routing recommendation acceptance invokes SupportAssignmentService")
    void testRoutingRecommendation_AcceptanceInvokesAssignmentService() {
        SupportQueueDto queue = new SupportQueueDto();
        queue.setQueueId("QUEUE-TECH-P2");
        queue.setName("Technical Support Queue");
        queue.setDepartmentId("DEPT-TECH");
        queue.setEnabled(true);

        when(supportQueueService.getAllQueues(anyString(), anyBoolean())).thenReturn(List.of(queue));

        List<TicketRoutingRecommendationResponse> recs = routingRecommendationService.generateRecommendations("HIRR-TK-101", "2", "ROLE_SUPPORT_AGENT");
        assertNotNull(recs);
        assertFalse(recs.isEmpty());

        TicketRoutingRecommendationEntity entity = TicketRoutingRecommendationEntity.builder()
                .id(30L)
                .ticketId(101L)
                .ticketReference("HIRR-TK-101")
                .recommendedQueueId("QUEUE-TECH-P2")
                .recommendedQueueName("Technical Support Queue")
                .routingScore(new BigDecimal("0.9500"))
                .status("GENERATED")
                .build();

        CurrentAssignmentDto currentAssignment = new CurrentAssignmentDto();
        currentAssignment.setTicketReference("HIRR-TK-101");
        currentAssignment.setAssignedQueueId("QUEUE-TECH-P2");

        when(routingRecommendationRepository.findById(30L)).thenReturn(Optional.of(entity));
        when(supportAssignmentService.assignTicket(anyString(), any(AssignTicketRequest.class), anyLong(), anyString()))
                .thenReturn(currentAssignment);

        DecisionRoutingRecommendationRequest decisionReq = DecisionRoutingRecommendationRequest.builder()
                .decision("ACCEPTED")
                .decisionNotes("Accepted queue match")
                .build();

        TicketRoutingRecommendationResponse decided = routingRecommendationService.decideRecommendation(
                "HIRR-TK-101", 30L, decisionReq, "2", "ROLE_SUPPORT_LEAD"
        );

        assertEquals("ACCEPTED", decided.getStatus());
        assertEquals("QUEUE-TECH-P2", decided.getResultingAssignmentId());
        verify(supportAssignmentService, times(1)).assignTicket(eq("HIRR-TK-101"), any(), anyLong(), anyString());
    }

    // =========================================================================
    // Test 6: Security Evaluator — Auditor Zero-Mutation Guard
    // =========================================================================
    @Test
    @DisplayName("TRIAGE-06: Auditor Zero-Mutation Guard: Auditor has read-only access and cannot accept or mutate triage")
    void testAuditorZeroMutationGuard() {
        // View triage allowed
        assertTrue(securityEvaluator.canViewTriage(adminPrincipal));
        assertTrue(securityEvaluator.canViewTriage(agentPrincipal));
        assertTrue(securityEvaluator.canViewTriage(auditorPrincipal));

        // Request triage analysis forbidden for auditor
        assertTrue(securityEvaluator.canRequestTriageAnalysis(agentPrincipal));
        assertFalse(securityEvaluator.canRequestTriageAnalysis(auditorPrincipal));

        // Review decisions forbidden for auditor
        assertTrue(securityEvaluator.canReviewTriageDecisions(agentPrincipal));
        assertFalse(securityEvaluator.canReviewTriageDecisions(auditorPrincipal));

        // Accept routing recommendations forbidden for auditor and agent (lead/manager only)
        assertTrue(securityEvaluator.canAcceptRoutingRecommendations(adminPrincipal));
        assertFalse(securityEvaluator.canAcceptRoutingRecommendations(agentPrincipal));
        assertFalse(securityEvaluator.canAcceptRoutingRecommendations(auditorPrincipal));
    }
}

