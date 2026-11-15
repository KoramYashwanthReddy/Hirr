package com.hyrrapp.modules.support.knowledge.search;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationRequest;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationResponse;
import com.hyrrapp.modules.support.ai.service.AiSupportService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.search.dto.*;
import com.hyrrapp.modules.support.knowledge.search.entity.KnowledgeRecommendationFeedbackEntity;
import com.hyrrapp.modules.support.knowledge.search.entity.KnowledgeSearchEventEntity;
import com.hyrrapp.modules.support.knowledge.search.repository.KnowledgeRecommendationFeedbackRepository;
import com.hyrrapp.modules.support.knowledge.search.repository.KnowledgeSearchEventRepository;
import com.hyrrapp.modules.support.knowledge.search.service.impl.ContextAwareHelpRecommendationServiceImpl;
import com.hyrrapp.modules.support.knowledge.search.service.impl.NaturalLanguageKnowledgeSearchServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class NaturalLanguageKnowledgeSearchServiceTest {

    @Mock
    private SupportKnowledgeArticleRepository articleRepository;

    @Mock
    private KnowledgeSearchEventRepository searchEventRepository;

    @Mock
    private KnowledgeRecommendationFeedbackRepository feedbackRepository;

    @Mock
    private AiSupportService aiSupportService;

    @InjectMocks
    private NaturalLanguageKnowledgeSearchServiceImpl searchService;

    private ContextAwareHelpRecommendationServiceImpl recommendationService;

    private SupportKnowledgeArticleEntity article1;
    private SupportKnowledgeArticleEntity article2;
    private SupportKnowledgeArticleEntity internalArticle;

    @BeforeEach
    void setUp() {
        recommendationService = new ContextAwareHelpRecommendationServiceImpl(
                searchService,
                articleRepository,
                feedbackRepository,
                searchEventRepository
        );

        article1 = SupportKnowledgeArticleEntity.builder()
                .id(1L)
                .articleId("ART-VERIF-101")
                .slug("company-account-verification-guide")
                .title("How to Complete Company Account Verification")
                .summary("Step-by-step instructions for submitting business tax credentials.")
                .content("Detailed instructions on submitting official employer verification documents and tax credentials.")
                .lifecycleState("PUBLISHED")
                .visibilityScope("PUBLIC")
                .primaryCategory("ACCOUNT_VERIFICATION")
                .tagsCsv("verification, company, tax, onboarding")
                .scopeType("GLOBAL")
                .estimatedReadTimeMinutes(4)
                .publishedAt(LocalDateTime.now().minusDays(2))
                .build();

        article2 = SupportKnowledgeArticleEntity.builder()
                .id(2L)
                .articleId("ART-SEC-202")
                .slug("troubleshooting-step-up-authentication")
                .title("Troubleshooting Step-Up Authentication")
                .summary("Resolving multi-factor authentication timeouts and identity verification.")
                .content("Troubleshooting timeout error 504 on step-up challenge verification.")
                .lifecycleState("PUBLISHED")
                .visibilityScope("REGISTERED_USERS")
                .primaryCategory("SECURITY")
                .tagsCsv("mfa, authentication, timeout")
                .scopeType("GLOBAL")
                .estimatedReadTimeMinutes(3)
                .publishedAt(LocalDateTime.now().minusDays(5))
                .build();

        internalArticle = SupportKnowledgeArticleEntity.builder()
                .id(3L)
                .articleId("ART-INT-303")
                .slug("internal-agent-tax-review-playbook")
                .title("Internal Agent Tax Review Playbook")
                .summary("Staff only guide for evaluating corporate tax certificates.")
                .content("Staff manual and fraud detection rules.")
                .lifecycleState("PUBLISHED")
                .visibilityScope("INTERNAL_SUPPORT")
                .primaryCategory("ACCOUNT_VERIFICATION")
                .tagsCsv("internal, fraud, tax")
                .scopeType("GLOBAL")
                .estimatedReadTimeMinutes(6)
                .publishedAt(LocalDateTime.now().minusDays(10))
                .build();

        lenient().when(articleRepository.findByLifecycleState("PUBLISHED"))
                .thenReturn(List.of(article1, article2, internalArticle));
    }

    // =========================================================================
    // Test 1: Natural-Language Search with Relevance Ranking & Fallback
    // =========================================================================
    @Test
    @DisplayName("NL-SEARCH-01: Natural-language query retrieves relevant published articles and computes relevance score")
    void testSearchArticles_ComputesRelevanceAndRanks() {
        NaturalLanguageSearchRequest req = NaturalLanguageSearchRequest.builder()
                .query("Why is my company verification still pending?")
                .build();

        NaturalLanguageSearchResponse res = searchService.searchArticles(req, "10", "ROLE_CANDIDATE", null);

        assertNotNull(res);
        assertFalse(res.getResults().isEmpty());
        SearchResultItemDto topResult = res.getResults().get(0);
        assertEquals("ART-VERIF-101", topResult.getArticleId());
        assertTrue(topResult.getRelevanceScore() > 0.30);
        assertNotNull(topResult.getMatchExplanation());
        verify(searchEventRepository, times(1)).save(any(KnowledgeSearchEventEntity.class));
    }

    // =========================================================================
    // Test 2: AI Query Expansion Integration
    // =========================================================================
    @Test
    @DisplayName("NL-SEARCH-02: AI query expansion enhances search when available")
    void testSearchArticles_WithAiExpansion() {
        ReflectionTestUtils.setField(searchService, "aiSupportService", aiSupportService);

        ExecuteAiOperationResponse mockAiRes = ExecuteAiOperationResponse.builder()
                .requestId("OP-100")
                .executionStatus("SUCCESS")
                .content("{\"intent\": \"ACCOUNT_VERIFICATION\", \"keywords\": [\"tax\", \"onboarding\"]}")
                .build();

        when(aiSupportService.executeOperation(any(ExecuteAiOperationRequest.class), anyString(), anyString()))
                .thenReturn(mockAiRes);

        NaturalLanguageSearchRequest req = NaturalLanguageSearchRequest.builder()
                .query("help with tax credentials onboarding")
                .build();

        NaturalLanguageSearchResponse res = searchService.searchArticles(req, "10", "ROLE_RECRUITER", "COMP-1");

        assertNotNull(res);
        assertTrue(res.isAiAssisted());
        assertEquals("ACCOUNT_VERIFICATION", res.getExtractedIntent());
    }

    // =========================================================================
    // Test 3: Role-based Visibility Scoping (Anti-Leakage)
    // =========================================================================
    @Test
    @DisplayName("NL-SEARCH-03: Candidate cannot see INTERNAL_SUPPORT articles")
    void testSearchArticles_CandidateCannotSeeInternalArticles() {
        NaturalLanguageSearchRequest req = NaturalLanguageSearchRequest.builder()
                .query("fraud review playbook")
                .build();

        NaturalLanguageSearchResponse resCandidate = searchService.searchArticles(req, "10", "ROLE_CANDIDATE", null);
        boolean containsInternal = resCandidate.getResults().stream()
                .anyMatch(r -> "ART-INT-303".equals(r.getArticleId()));
        assertFalse(containsInternal, "Candidate must never see INTERNAL_SUPPORT articles");

        NaturalLanguageSearchResponse resAgent = searchService.searchArticles(req, "20", "ROLE_SUPPORT_AGENT", null);
        boolean agentContainsInternal = resAgent.getResults().stream()
                .anyMatch(r -> "ART-INT-303".equals(r.getArticleId()));
        assertTrue(agentContainsInternal, "Support Agent is authorized to view INTERNAL_SUPPORT articles");
    }

    // =========================================================================
    // Test 4: Context-Aware Recommendations from Ticket Drafting
    // =========================================================================
    @Test
    @DisplayName("NL-SEARCH-04: Contextual help recommendations generated from ticket subject & description")
    void testContextualHelpRecommendations() {
        ContextualRecommendationRequest req = ContextualRecommendationRequest.builder()
                .contextType("TICKET_CREATION")
                .subject("Cannot complete company tax verification")
                .description("Encountering error when uploading official documents.")
                .limit(3)
                .build();

        ContextualRecommendationResponse res = recommendationService.recommendHelpArticles(req, "10", "ROLE_COMPANY_ADMIN", "COMP-1");

        assertNotNull(res);
        assertEquals("TICKET_CREATION", res.getContextType());
        assertFalse(res.getRecommendations().isEmpty());
        assertEquals("ART-VERIF-101", res.getRecommendations().get(0).getArticleId());
        assertNotNull(res.getContextualBasis());
    }

    // =========================================================================
    // Test 5: Recommendation Feedback & Auditor Zero-Mutation Guard
    // =========================================================================
    @Test
    @DisplayName("NL-SEARCH-05: Recommendation feedback submission and Auditor Zero-Mutation Guard")
    void testRecommendationFeedback_AndAuditorGuard() {
        when(feedbackRepository.save(any(KnowledgeRecommendationFeedbackEntity.class))).thenAnswer(i -> {
            KnowledgeRecommendationFeedbackEntity e = i.getArgument(0);
            e.setId(99L);
            return e;
        });

        SubmitRecommendationFeedbackRequest fbReq = SubmitRecommendationFeedbackRequest.builder()
                .articleId("ART-VERIF-101")
                .contextType("TICKET_CREATION")
                .feedbackType("DEFLECTED_TICKET")
                .rating(5)
                .feedbackNotes("Article solved my question completely without ticket creation.")
                .build();

        RecommendationFeedbackResponse fbRes = recommendationService.submitFeedback(fbReq, "10", "ROLE_COMPANY_ADMIN", "COMP-1");
        assertNotNull(fbRes);
        assertEquals("RECORDED", fbRes.getStatus());

        // Auditor Zero-Mutation Guard
        assertThrows(AccessDeniedException.class, () -> {
            recommendationService.submitFeedback(fbReq, "30", "ROLE_SUPPORT_AUDITOR", "GLOBAL");
        });
    }

    // =========================================================================
    // Test 6: SupportSecurityEvaluator Permitted & Blocked Verification
    // =========================================================================
    @Test
    @DisplayName("NL-SEARCH-06: SupportSecurityEvaluator enforces Module 83 permissions and auditor restrictions")
    void testSupportSecurityEvaluator_Permissions() {
        SupportSecurityEvaluator evaluator = new SupportSecurityEvaluator(null);

        UserPrincipal candidate = UserPrincipal.builder()
                .id(1L)
                .email("user@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();

        UserPrincipal auditor = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        UserPrincipal admin = UserPrincipal.builder()
                .id(3L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        // Candidate can search and submit feedback
        assertTrue(evaluator.canSearchKnowledgeBase(candidate));
        assertTrue(evaluator.canGetHelpRecommendations(candidate));
        assertTrue(evaluator.canSubmitRecommendationFeedback(candidate));
        assertFalse(evaluator.canViewKnowledgeSearchMetrics(candidate));

        // Auditor can search and view metrics, but is BLOCKED from feedback mutation
        assertTrue(evaluator.canSearchKnowledgeBase(auditor));
        assertTrue(evaluator.canGetHelpRecommendations(auditor));
        assertFalse(evaluator.canSubmitRecommendationFeedback(auditor)); // Blocked!
        assertTrue(evaluator.canViewKnowledgeSearchMetrics(auditor));

        // Admin has all permissions
        assertTrue(evaluator.canSearchKnowledgeBase(admin));
        assertTrue(evaluator.canGetHelpRecommendations(admin));
        assertTrue(evaluator.canSubmitRecommendationFeedback(admin));
        assertTrue(evaluator.canViewKnowledgeSearchMetrics(admin));
    }
}

