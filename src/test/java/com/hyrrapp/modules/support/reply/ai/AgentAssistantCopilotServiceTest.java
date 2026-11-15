package com.hyrrapp.modules.support.reply.ai;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationRequest;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationResponse;
import com.hyrrapp.modules.support.ai.service.AiSupportService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.notes.dto.InternalNoteDto;
import com.hyrrapp.modules.support.notes.service.SupportInternalNoteService;
import com.hyrrapp.modules.support.reply.ai.dto.*;
import com.hyrrapp.modules.support.reply.ai.entity.AiConversationSummaryEntity;
import com.hyrrapp.modules.support.reply.ai.entity.AiReplyDraftEntity;
import com.hyrrapp.modules.support.reply.ai.entity.AiTroubleshootingRecommendationEntity;
import com.hyrrapp.modules.support.reply.ai.repository.AiConversationSummaryRepository;
import com.hyrrapp.modules.support.reply.ai.repository.AiReplyDraftRepository;
import com.hyrrapp.modules.support.reply.ai.repository.AiTroubleshootingRecommendationRepository;
import com.hyrrapp.modules.support.reply.ai.service.impl.AgentAssistantOrchestrationServiceImpl;
import com.hyrrapp.modules.support.reply.ai.service.impl.AgentConversationSummarizationServiceImpl;
import com.hyrrapp.modules.support.reply.ai.service.impl.AgentReplyAssistanceServiceImpl;
import com.hyrrapp.modules.support.reply.ai.service.impl.AgentTroubleshootingRecommendationServiceImpl;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AgentAssistantCopilotServiceTest {

    @Mock
    private AiReplyDraftRepository draftRepository;

    @Mock
    private AiConversationSummaryRepository summaryRepository;

    @Mock
    private AiTroubleshootingRecommendationRepository recommendationRepository;

    @Mock
    private SupportTicketService supportTicketService;

    @Mock
    private SupportConversationService conversationService;

    @Mock
    private SupportInternalNoteService internalNoteService;

    @Mock
    private SupportKnowledgeArticleRepository articleRepository;

    @Mock
    private AiSupportService aiSupportService;

    private AgentReplyAssistanceServiceImpl replyService;
    private AgentConversationSummarizationServiceImpl summaryService;
    private AgentTroubleshootingRecommendationServiceImpl troubleshootingService;
    private AgentAssistantOrchestrationServiceImpl orchestrationService;

    private TicketDto ticket;
    private SupportMessageDto message1;
    private SupportMessageDto message2;
    private InternalNoteDto internalNote;

    @BeforeEach
    void setUp() {
        replyService = new AgentReplyAssistanceServiceImpl(
                draftRepository, supportTicketService, conversationService,
                internalNoteService, articleRepository
        );

        summaryService = new AgentConversationSummarizationServiceImpl(
                summaryRepository, supportTicketService, conversationService
        );

        troubleshootingService = new AgentTroubleshootingRecommendationServiceImpl(
                recommendationRepository, supportTicketService, articleRepository
        );

        orchestrationService = new AgentAssistantOrchestrationServiceImpl(
                replyService, summaryService, troubleshootingService,
                draftRepository, summaryRepository, recommendationRepository
        );

        ticket = TicketDto.builder()
                .id(101L)
                .publicReference("HIRR-TK-1001")
                .subject("Cannot complete company tax verification")
                .description("Customer experiencing 504 gateway timeout on tax document upload.")
                .status("OPEN")
                .priority("HIGH")
                .companyId("COMP-ACME")
                .categoryName("Account Verification")
                .build();

        message1 = new SupportMessageDto(
                1L, "MSG-1", "CONV-1", "HIRR-TK-1001", 10L, "customer@acme.com",
                "John Doe", "ROLE_COMPANY_ADMIN", "CUSTOMER",
                "I am getting an error 504 when uploading my tax certificate.",
                "PUBLIC", "COMP-ACME", false, null, "IDEM-1",
                Instant.now().minusSeconds(3600), Instant.now().minusSeconds(3600), 0L
        );

        message2 = new SupportMessageDto(
                2L, "MSG-2", "CONV-1", "HIRR-TK-1001", 20L, "agent@hyrrapp.internal",
                "Support Agent", "ROLE_SUPPORT_AGENT", "AGENT",
                "Could you verify the PDF file size is below 5MB?",
                "PUBLIC", "COMP-ACME", false, null, "IDEM-2",
                Instant.now().minusSeconds(1800), Instant.now().minusSeconds(1800), 0L
        );

        internalNote = InternalNoteDto.builder()
                .id(1L)
                .noteId("NOTE-1")
                .ticketReference("HIRR-TK-1001")
                .authorUserId(20L)
                .authorName("Agent Smith")
                .content("CONFIDENTIAL NOTE: Gateway timeout observed on Stripe webhook during Kyb document ingestion.")
                .createdAt(Instant.now().minusSeconds(1200))
                .build();

        lenient().when(supportTicketService.findTicketByReference("HIRR-TK-1001"))
                .thenReturn(Optional.of(ticket));

        SupportMessagePageResponse pageResponse = new SupportMessagePageResponse(
                "CONV-1", "HIRR-TK-1001", List.of(message1, message2), 0, 10, 2L, 1, false, false
        );
        lenient().when(conversationService.getConversationMessages(anyString(), anyInt(), anyInt(), anyLong(), anyString(), anyBoolean(), any()))
                .thenReturn(pageResponse);
    }

    // =========================================================================
    // Test 1: Agent Reply Draft Generation & No-Auto-Send Invariant
    // =========================================================================
    @Test
    @DisplayName("COPILOT-01: Generate editable reply draft without automatically sending to customer")
    void testGenerateReplyDraft_NoAutoSendInvariant() {
        when(draftRepository.save(any(AiReplyDraftEntity.class))).thenAnswer(i -> {
            AiReplyDraftEntity e = i.getArgument(0);
            e.setId(10L);
            return e;
        });

        GenerateReplyDraftRequest req = GenerateReplyDraftRequest.builder()
                .refinementType("MORE_PROFESSIONAL")
                .includeInternalNotes(true)
                .build();

        AiReplyDraftResponse res = replyService.generateReplyDraft("HIRR-TK-1001", req, "20", "ROLE_SUPPORT_AGENT", "COMP-ACME");

        assertNotNull(res);
        assertEquals("READY", res.getStatus());
        assertNotNull(res.getDraftContent());
        assertTrue(res.getDraftContent().contains("HirrApp"));

        // Invariant: Verify conversationService was NEVER invoked to send or post message
        verify(conversationService, never()).postMessage(anyString(), any(), anyLong(), anyString(), anyString(), anyString(), anyBoolean(), any());
    }

    // =========================================================================
    // Test 2: Internal Note Separation (Zero Leakage into Draft)
    // =========================================================================
    @Test
    @DisplayName("COPILOT-02: Public vs Internal note separation guarantees confidential notes are not leaked")
    void testInternalNotesSeparation_NoLeakage() {
        when(internalNoteService.getInternalNotes(anyString(), anyLong(), anyString(), anyBoolean(), any()))
                .thenReturn(List.of(internalNote));

        when(draftRepository.save(any(AiReplyDraftEntity.class))).thenAnswer(i -> i.getArgument(0));

        GenerateReplyDraftRequest req = GenerateReplyDraftRequest.builder()
                .includeInternalNotes(true)
                .build();

        AiReplyDraftResponse res = replyService.generateReplyDraft("HIRR-TK-1001", req, "20", "ROLE_SUPPORT_AGENT", "COMP-ACME");

        assertNotNull(res);
        assertFalse(res.getDraftContent().toLowerCase().contains("confidential note:"), "Draft must never leak confidential internal note tags");
    }

    // =========================================================================
    // Test 3: Structured Conversation Summarization
    // =========================================================================
    @Test
    @DisplayName("COPILOT-03: Generate structured conversation summary preserving original messages")
    void testConversationSummarization_StructuredSections() {
        when(summaryRepository.save(any(AiConversationSummaryEntity.class))).thenAnswer(i -> {
            AiConversationSummaryEntity e = i.getArgument(0);
            e.setId(50L);
            return e;
        });

        AiConversationSummaryResponse res = summaryService.generateSummary("HIRR-TK-1001", "20", "ROLE_SUPPORT_AGENT", "COMP-ACME");

        assertNotNull(res);
        assertNotNull(res.getIssueOverview());
        assertNotNull(res.getCustomerObjective());
        assertNotNull(res.getImportantFacts());
        assertNotNull(res.getCurrentStatus());
        assertEquals(2, res.getSourceMessageCount());
        assertFalse(res.isStale());
    }

    // =========================================================================
    // Test 4: Grounded Troubleshooting Recommendations
    // =========================================================================
    @Test
    @DisplayName("COPILOT-04: Generate troubleshooting recommendations grounded in knowledge and diagnostic playbooks")
    void testTroubleshootingRecommendations_Grounded() {
        SupportKnowledgeArticleEntity article = SupportKnowledgeArticleEntity.builder()
                .articleId("ART-VERIF-101")
                .title("Account Verification Guide")
                .summary("Steps to verify tax documents.")
                .lifecycleState("PUBLISHED")
                .build();

        when(articleRepository.findByLifecycleState("PUBLISHED")).thenReturn(List.of(article));
        when(recommendationRepository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));

        List<AiTroubleshootingRecommendationResponse> recs = troubleshootingService.generateTroubleshootingRecommendations(
                "HIRR-TK-1001", "20", "ROLE_SUPPORT_AGENT", "COMP-ACME"
        );

        assertNotNull(recs);
        assertFalse(recs.isEmpty());
        AiTroubleshootingRecommendationResponse r = recs.get(0);
        assertNotNull(r.getTitle());
        assertNotNull(r.getStepsToPerform());
        assertEquals("PENDING", r.getDecisionStatus());
        assertFalse(r.isDestructive(), "Diagnostic recommendations must not be destructive");
    }

    // =========================================================================
    // Test 5: Draft Insert & Lifecycle Management
    // =========================================================================
    @Test
    @DisplayName("COPILOT-05: Mark draft INSERTED populates composer without triggering automatic send")
    void testMarkDraftInserted_Lifecycle() {
        AiReplyDraftEntity draft = AiReplyDraftEntity.builder()
                .draftId("DFT-100")
                .ticketReference("HIRR-TK-1001")
                .draftContent("Suggested draft content")
                .status("READY")
                .build();

        when(draftRepository.findByDraftId("DFT-100")).thenReturn(Optional.of(draft));
        when(draftRepository.save(any(AiReplyDraftEntity.class))).thenAnswer(i -> i.getArgument(0));

        AiReplyDraftResponse res = replyService.markDraftInserted("HIRR-TK-1001", "DFT-100", "20", "ROLE_SUPPORT_AGENT");
        assertEquals("INSERTED", res.getStatus());
        verify(conversationService, never()).postMessage(anyString(), any(), anyLong(), anyString(), anyString(), anyString(), anyBoolean(), any());
    }

    // =========================================================================
    // Test 6: Security Evaluator & Auditor Zero-Mutation Guard
    // =========================================================================
    @Test
    @DisplayName("COPILOT-06: SupportSecurityEvaluator enforces Module 84 permissions and Auditor Zero-Mutation Guard")
    void testSecurityEvaluator_AuditorGuard() {
        SupportSecurityEvaluator evaluator = new SupportSecurityEvaluator(null);

        UserPrincipal agent = UserPrincipal.builder()
                .id(20L)
                .email("agent@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        UserPrincipal auditor = UserPrincipal.builder()
                .id(30L)
                .email("auditor@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        // Agent can generate drafts and decide recommendations
        assertTrue(evaluator.canGenerateAiReplyDrafts(agent));
        assertTrue(evaluator.canGenerateAiConversationSummaries(agent));
        assertTrue(evaluator.canGenerateAiTroubleshootingRecs(agent));
        assertTrue(evaluator.canDecideAiTroubleshootingRecs(agent));

        // Auditor can read/view overviews and summaries, but is BLOCKED from mutating drafts or deciding recs
        assertTrue(evaluator.canViewAiAssistantOverview(auditor));
        assertTrue(evaluator.canGenerateAiConversationSummaries(auditor));
        assertTrue(evaluator.canGenerateAiTroubleshootingRecs(auditor));
        assertFalse(evaluator.canGenerateAiReplyDrafts(auditor)); // Blocked!
        assertFalse(evaluator.canDecideAiTroubleshootingRecs(auditor)); // Blocked!
    }
}

