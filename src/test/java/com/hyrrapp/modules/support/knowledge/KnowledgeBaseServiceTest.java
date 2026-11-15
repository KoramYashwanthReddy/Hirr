package com.hyrrapp.modules.support.knowledge;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.knowledge.dto.*;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeContentSanitizer;
import com.hyrrapp.modules.support.knowledge.service.impl.KnowledgeBaseServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KnowledgeBaseServiceTest {

    @Mock
    private SupportKnowledgeArticleRepository articleRepository;

    @Spy
    private KnowledgeContentSanitizer contentSanitizer = new KnowledgeContentSanitizer();

    @InjectMocks
    private KnowledgeBaseServiceImpl knowledgeService;

    private SupportKnowledgeArticleEntity sampleArticle;

    @BeforeEach
    void setUp() {
        sampleArticle = SupportKnowledgeArticleEntity.builder()
                .id(1L)
                .articleId("ART-TEST-001")
                .slug("how-to-configure-sso-login")
                .title("How to Configure SSO Login")
                .summary("Detailed guide on configuring SAML 2.0 and Okta integration")
                .content("<h2>Configuring SAML 2.0</h2><p>Follow steps below to upload metadata.</p>")
                .articleType("PROCEDURE_HOWTO")
                .lifecycleState("DRAFT")
                .visibilityScope("INTERNAL_SUPPORT")
                .scopeType("GLOBAL")
                .scopeId(null)
                .primaryCategory("SECURITY")
                .tagsCsv("sso,saml,okta")
                .languageCode("en")
                .estimatedReadTimeMinutes(3)
                .viewCount(10)
                .authorId("user-101")
                .authorName("Agent Smith")
                .lastModifiedBy("Agent Smith")
                .version(1L)
                .createdAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();
    }

    @Test
    @DisplayName("Overview: computes counts of total, published, draft, unpublished, and archived articles")
    void testGetOverview() {
        SupportKnowledgeArticleEntity pubArticle = SupportKnowledgeArticleEntity.builder()
                .articleId("ART-TEST-PUB")
                .lifecycleState("PUBLISHED")
                .articleType("FAQ")
                .visibilityScope("PUBLIC")
                .viewCount(42)
                .build();

        when(articleRepository.findAll()).thenReturn(List.of(sampleArticle, pubArticle));

        KnowledgeBaseOverviewDto overview = knowledgeService.getOverview(null);

        assertNotNull(overview);
        assertEquals(2, overview.getTotalArticles());
        assertEquals(1, overview.getDraftArticles());
        assertEquals(1, overview.getPublishedArticles());
        assertEquals(52, overview.getTotalViews());
        assertEquals(1L, overview.getArticlesByType().get("PROCEDURE_HOWTO"));
        assertEquals(1L, overview.getArticlesByType().get("FAQ"));
    }

    @Test
    @DisplayName("Create Article: validates input, sanitizes content, creates slug, and persists draft")
    void testCreateArticleDraft() {
        CreateKnowledgeArticleRequest request = CreateKnowledgeArticleRequest.builder()
                .title("New Candidate Verification Protocol")
                .summary("Guidance on identity documents")
                .content("<script>alert('xss')</script><p>Verify government ID.</p>")
                .articleType("GENERAL_GUIDE")
                .visibilityScope("INTERNAL_SUPPORT")
                .primaryCategory("VERIFICATION")
                .tags(List.of("verification", "kyc"))
                .publishImmediately(false)
                .build();

        when(articleRepository.existsByArticleId(anyString())).thenReturn(false);
        when(articleRepository.existsBySlug(anyString())).thenReturn(false);
        when(articleRepository.save(any(SupportKnowledgeArticleEntity.class)))
                .thenAnswer(inv -> {
                    SupportKnowledgeArticleEntity e = inv.getArgument(0);
                    e.setId(2L);
                    return e;
                });

        KnowledgeArticleDto result = knowledgeService.createArticle(request, "agent-1", "Agent Cooper", "ROLE_SUPPORT_AGENT");

        assertNotNull(result);
        assertEquals("DRAFT", result.getLifecycleState());
        assertEquals("INTERNAL_SUPPORT", result.getVisibilityScope());
        assertFalse(result.getContent().contains("<script>"), "Content must be sanitized against script tags");
        assertTrue(result.getContent().contains("<p>Verify government ID.</p>"));
        assertTrue(result.getSlug().contains("candidate-verification"));
    }

    @Test
    @DisplayName("Update Article: enforces optimistic version locking, rejecting stale requests with 409 CONFLICT")
    void testUpdateArticleVersionConflict() {
        UpdateKnowledgeArticleRequest request = UpdateKnowledgeArticleRequest.builder()
                .title("Updated Title")
                .summary("Updated Summary")
                .content("<p>Updated Content</p>")
                .expectedVersion(0L) // Stale version (current is 1L)
                .build();

        when(articleRepository.findByArticleId("ART-TEST-001")).thenReturn(Optional.of(sampleArticle));

        assertThrows(ResponseStatusException.class, () ->
                knowledgeService.updateArticle("ART-TEST-001", request, "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Update Article: succeeds when version matches, updating content and sanitizer metrics")
    void testUpdateArticleSuccess() {
        UpdateKnowledgeArticleRequest request = UpdateKnowledgeArticleRequest.builder()
                .title("Revised SSO Login Guide")
                .summary("Updated guidance")
                .content("<p>Updated content with 10 words to verify read time calculation properly.</p>")
                .expectedVersion(1L)
                .build();

        when(articleRepository.findByArticleId("ART-TEST-001")).thenReturn(Optional.of(sampleArticle));
        when(articleRepository.save(any(SupportKnowledgeArticleEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        KnowledgeArticleDto result = knowledgeService.updateArticle("ART-TEST-001", request, "editor@hyrrapp.com");

        assertNotNull(result);
        assertEquals("Revised SSO Login Guide", result.getTitle());
        assertEquals("editor@hyrrapp.com", result.getLastModifiedBy());
    }

    @Test
    @DisplayName("Publish Article: transitions DRAFT to PUBLISHED and sets published timestamp and publisher")
    void testPublishArticle() {
        when(articleRepository.findByArticleId("ART-TEST-001")).thenReturn(Optional.of(sampleArticle));
        when(articleRepository.save(any(SupportKnowledgeArticleEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ArticleLifecycleOperationResultDto res = knowledgeService.publishArticle("ART-TEST-001", "publisher@hyrrapp.com");

        assertNotNull(res);
        assertEquals("PUBLISHED", res.getCurrentState());
        assertEquals("PUBLISHED", sampleArticle.getLifecycleState());
        assertEquals("publisher@hyrrapp.com", sampleArticle.getPublishedBy());
        assertNotNull(sampleArticle.getPublishedAt());
    }

    @Test
    @DisplayName("Unpublish Article: transitions PUBLISHED article to UNPUBLISHED, rejecting non-published articles")
    void testUnpublishArticle() {
        sampleArticle.setLifecycleState("PUBLISHED");

        when(articleRepository.findByArticleId("ART-TEST-001")).thenReturn(Optional.of(sampleArticle));
        when(articleRepository.save(any(SupportKnowledgeArticleEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ArticleLifecycleOperationResultDto res = knowledgeService.unpublishArticle("ART-TEST-001", "admin@hyrrapp.com");

        assertNotNull(res);
        assertEquals("UNPUBLISHED", res.getCurrentState());
        assertEquals("UNPUBLISHED", sampleArticle.getLifecycleState());
    }

    @Test
    @DisplayName("Unpublish Article: throws BadRequestException if article is in DRAFT state")
    void testUnpublishDraftRejection() {
        sampleArticle.setLifecycleState("DRAFT");
        when(articleRepository.findByArticleId("ART-TEST-001")).thenReturn(Optional.of(sampleArticle));

        assertThrows(BadRequestException.class, () ->
                knowledgeService.unpublishArticle("ART-TEST-001", "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Archive Article: transitions article to ARCHIVED state and blocks direct updates")
    void testArchiveArticle() {
        when(articleRepository.findByArticleId("ART-TEST-001")).thenReturn(Optional.of(sampleArticle));
        when(articleRepository.save(any(SupportKnowledgeArticleEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ArticleLifecycleOperationResultDto res = knowledgeService.archiveArticle("ART-TEST-001", "admin@hyrrapp.com");

        assertNotNull(res);
        assertEquals("ARCHIVED", res.getCurrentState());
        assertEquals("ARCHIVED", sampleArticle.getLifecycleState());
        assertNotNull(sampleArticle.getArchivedAt());

        // Attempting to update an archived article should fail
        UpdateKnowledgeArticleRequest updateReq = UpdateKnowledgeArticleRequest.builder()
                .title("Fail")
                .summary("Fail")
                .content("<p>Fail</p>")
                .expectedVersion(1L)
                .build();

        assertThrows(BadRequestException.class, () ->
                knowledgeService.updateArticle("ART-TEST-001", updateReq, "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Reader Search: returns published articles matching role visibility scoping")
    void testSearchPublishedArticles() {
        sampleArticle.setLifecycleState("PUBLISHED");
        sampleArticle.setVisibilityScope("PUBLIC");

        Page<SupportKnowledgeArticleEntity> page = new PageImpl<>(List.of(sampleArticle));
        when(articleRepository.searchPublishedForReader(eq("SSO"), anyCollection(), any(Pageable.class)))
                .thenReturn(page);

        Page<KnowledgeArticleDto> result = knowledgeService.searchPublishedArticles("SSO", "ROLE_USER", PageRequest.of(0, 10));

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("ART-TEST-001", result.getContent().get(0).getArticleId());
    }

    @Test
    @DisplayName("Reader Detail by Slug: increments view count and returns article if permitted")
    void testGetPublishedArticleBySlug() {
        sampleArticle.setLifecycleState("PUBLISHED");
        sampleArticle.setVisibilityScope("AUTHENTICATED_CUSTOMERS");

        when(articleRepository.findBySlug("how-to-configure-sso-login")).thenReturn(Optional.of(sampleArticle));
        when(articleRepository.save(any(SupportKnowledgeArticleEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // Authenticated customer can read AUTHENTICATED_CUSTOMERS
        Optional<KnowledgeArticleDto> result = knowledgeService.getPublishedArticleBySlug(
                "how-to-configure-sso-login", "ROLE_USER");

        assertTrue(result.isPresent());
        assertEquals(11, sampleArticle.getViewCount(), "View count should increment on reader access");

        // Anonymous user cannot read AUTHENTICATED_CUSTOMERS
        Optional<KnowledgeArticleDto> anonResult = knowledgeService.getPublishedArticleBySlug(
                "how-to-configure-sso-login", "ROLE_ANONYMOUS");
        assertFalse(anonResult.isPresent(), "Anonymous user must not see customer-scoped article");
    }
}

