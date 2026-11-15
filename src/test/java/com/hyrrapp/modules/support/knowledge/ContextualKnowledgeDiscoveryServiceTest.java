package com.hyrrapp.modules.support.knowledge;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.dto.*;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeContextMappingEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeContextMappingRepository;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeGovernanceService;
import com.hyrrapp.modules.support.knowledge.service.impl.ContextualKnowledgeDiscoveryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContextualKnowledgeDiscoveryServiceTest {

    @Mock
    private SupportKnowledgeContextMappingRepository mappingRepository;

    @Mock
    private SupportKnowledgeArticleRepository articleRepository;

    @Mock
    private KnowledgeGovernanceService governanceService;

    @InjectMocks
    private ContextualKnowledgeDiscoveryServiceImpl discoveryService;

    private UserPrincipal supportAgent;
    private UserPrincipal regularUser;
    private SupportKnowledgeArticleEntity article1;
    private SupportKnowledgeArticleEntity articleDraft;
    private SupportKnowledgeContextMappingEntity mapping1;

    @BeforeEach
    void setUp() {
        supportAgent = UserPrincipal.builder()
                .id(101L)
                .email("agent@hirrapp.com")
                .firstName("Support")
                .lastName("Agent")
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .supportRoles(Set.of("ROLE_SUPPORT_AGENT"))
                .build();

        regularUser = UserPrincipal.builder()
                .id(202L)
                .email("candidate@hirrapp.com")
                .firstName("John")
                .lastName("Doe")
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_USER")))
                .supportRoles(Collections.emptySet())
                .build();

        article1 = SupportKnowledgeArticleEntity.builder()
                .id(1L)
                .articleId("ART-SOP-ESCALATE-01")
                .title("Standard Escalation Procedures")
                .slug("standard-escalation-procedures")
                .summary("Step-by-step guidance on escalating critical customer issues.")
                .content("Escalate issues when SLA breaches or specialist input is required.")
                .primaryCategory("CAT-SOP")
                .lifecycleState("PUBLISHED")
                .visibilityScope("INTERNAL_SUPPORT")
                .viewCount(42)
                .estimatedReadTimeMinutes(4)
                .authorId("lead-user")
                .authorName("Lead Support")
                .lastModifiedBy("lead-user")
                .createdAt(LocalDateTime.now().minusDays(5))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();

        articleDraft = SupportKnowledgeArticleEntity.builder()
                .id(2L)
                .articleId("ART-DRAFT-01")
                .title("Unpublished Draft Article")
                .slug("unpublished-draft")
                .summary("Draft summary")
                .content("Draft content")
                .primaryCategory("CAT-SOP")
                .authorId("agent-01")
                .authorName("Agent One")
                .lastModifiedBy("agent-01")
                .lifecycleState("DRAFT")
                .visibilityScope("INTERNAL_SUPPORT")
                .build();

        mapping1 = SupportKnowledgeContextMappingEntity.builder()
                .id(10L)
                .mappingId("MAP-CTX-SOP-01")
                .contextId("SUPPORT_TICKET")
                .articleId("ART-SOP-ESCALATE-01")
                .targetRole("ROLE_SUPPORT_AGENT")
                .priorityWeight(75)
                .active(true)
                .description("Escalation protocol for support ticket workspace")
                .build();
    }

    @Test
    @DisplayName("Should reject unsupported application context with BadRequestException")
    void shouldRejectUnsupportedContext() {
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                discoveryService.discoverContextualArticles("INVALID_CONTEXT_XYZ", null, null, 5, supportAgent));

        assertTrue(ex.getMessage().contains("Unsupported application context"));
    }

    @Test
    @DisplayName("Should discover contextual articles with direct mapping and deterministic score calculation")
    void shouldDiscoverContextualArticlesWithDirectMapping() {
        when(mappingRepository.findByContextIdAndActiveTrueOrderByPriorityWeightDesc("SUPPORT_TICKET"))
                .thenReturn(List.of(mapping1));
        when(articleRepository.findByArticleId("ART-SOP-ESCALATE-01"))
                .thenReturn(Optional.of(article1));

        // When discovering with topic matching title
        ContextualDiscoveryResponseDto response = discoveryService.discoverContextualArticles(
                "SUPPORT_TICKET", "Escalation", "CAT-SOP", 5, supportAgent);

        assertNotNull(response);
        assertEquals("SUPPORT_TICKET", response.getContextId());
        assertFalse(response.isFallback());
        assertEquals(1, response.getTotalMatches());

        ContextualArticleMatchDto match = response.getMatchedArticles().get(0);
        assertEquals("ART-SOP-ESCALATE-01", match.getArticle().getArticleId());
        assertEquals("EXACT_CONTEXT_MAPPING", match.getMatchReason());

        // Base 75 + role match (20) + title topic match (15) + category match (10) = 120 -> clamped to 100
        assertEquals(100, match.getRelevanceScore());
    }

    @Test
    @DisplayName("Should deduplicate matches retaining the highest relevance score")
    void shouldDeduplicateMatchesRetainingHighestScore() {
        SupportKnowledgeContextMappingEntity mappingLower = SupportKnowledgeContextMappingEntity.builder()
                .id(11L)
                .mappingId("MAP-CTX-SOP-02")
                .contextId("SUPPORT_TICKET")
                .articleId("ART-SOP-ESCALATE-01")
                .targetRole("ALL")
                .priorityWeight(50)
                .active(true)
                .build();

        when(mappingRepository.findByContextIdAndActiveTrueOrderByPriorityWeightDesc("SUPPORT_TICKET"))
                .thenReturn(List.of(mapping1, mappingLower));
        when(articleRepository.findByArticleId("ART-SOP-ESCALATE-01"))
                .thenReturn(Optional.of(article1));

        ContextualDiscoveryResponseDto response = discoveryService.discoverContextualArticles(
                "SUPPORT_TICKET", null, null, 5, supportAgent);

        assertNotNull(response);
        // Only 1 deduplicated entry returned
        assertEquals(1, response.getMatchedArticles().size());
        assertEquals("ART-SOP-ESCALATE-01", response.getMatchedArticles().get(0).getArticle().getArticleId());
        // Highest base weight mapping (75 + role match 20 = 95)
        assertEquals(95, response.getMatchedArticles().get(0).getRelevanceScore());
    }

    @Test
    @DisplayName("Should trigger fallback discovery when no direct context mappings match")
    void shouldTriggerFallbackWhenNoDirectMappings() {
        when(mappingRepository.findByContextIdAndActiveTrueOrderByPriorityWeightDesc("BILLING_WORKSPACE"))
                .thenReturn(Collections.emptyList());

        Page<SupportKnowledgeArticleEntity> fallbackPage = new PageImpl<>(List.of(article1));
        when(articleRepository.searchPublishedForReaderWithCategory(isNull(), isNull(), anySet(), any(Pageable.class)))
                .thenReturn(fallbackPage);

        ContextualDiscoveryResponseDto response = discoveryService.discoverContextualArticles(
                "BILLING_WORKSPACE", null, null, 5, supportAgent);

        assertNotNull(response);
        assertTrue(response.isFallback());
        assertNotNull(response.getFallbackReason());
        assertEquals(1, response.getTotalMatches());
        assertEquals("FALLBACK_DISCOVERY", response.getMatchedArticles().get(0).getMatchReason());
    }

    @Test
    @DisplayName("Should filter out unpublished draft articles during discovery")
    void shouldFilterOutUnpublishedDraftArticles() {
        SupportKnowledgeContextMappingEntity mappingDraft = SupportKnowledgeContextMappingEntity.builder()
                .id(12L)
                .mappingId("MAP-CTX-DRAFT")
                .contextId("SUPPORT_TICKET")
                .articleId("ART-DRAFT-01")
                .priorityWeight(80)
                .active(true)
                .build();

        when(mappingRepository.findByContextIdAndActiveTrueOrderByPriorityWeightDesc("SUPPORT_TICKET"))
                .thenReturn(List.of(mappingDraft));
        when(articleRepository.findByArticleId("ART-DRAFT-01"))
                .thenReturn(Optional.of(articleDraft));

        // Fallback mock since direct match is filtered out
        Page<SupportKnowledgeArticleEntity> fallbackPage = new PageImpl<>(Collections.emptyList());
        when(articleRepository.searchPublishedForReaderWithCategory(isNull(), isNull(), anySet(), any(Pageable.class)))
                .thenReturn(fallbackPage);

        ContextualDiscoveryResponseDto response = discoveryService.discoverContextualArticles(
                "SUPPORT_TICKET", null, null, 5, supportAgent);

        assertNotNull(response);
        assertTrue(response.isFallback());
        assertEquals(0, response.getTotalMatches());
    }

    @Test
    @DisplayName("Should generate Help Center Landing DTO with categories and role-specific recommendations")
    void shouldGenerateHelpCenterLanding() {
        KnowledgeCategoryDto catDto = KnowledgeCategoryDto.builder()
                .categoryId("CAT-SOP")
                .name("Standard Operating Procedures")
                .slug("sop")
                .build();

        when(governanceService.listCategoriesTree(true)).thenReturn(List.of(catDto));

        Page<SupportKnowledgeArticleEntity> recPage = new PageImpl<>(List.of(article1));
        when(articleRepository.searchPublishedForReader(isNull(), anySet(), any(Pageable.class)))
                .thenReturn(recPage);

        HelpCenterLandingDto landing = discoveryService.getHelpCenterLanding(supportAgent);

        assertNotNull(landing);
        assertEquals("ROLE_SUPPORT_AGENT", landing.getUserRole());
        assertEquals("SUPPORT_OPERATIONS", landing.getRoleFamily());
        assertEquals(1, landing.getCategories().size());
        assertEquals(1, landing.getRecommendedArticles().size());
        assertEquals(9, landing.getSupportedContexts().size());
        assertTrue(landing.getSupportedContexts().contains("SUPPORT_TICKET"));
    }

    @Test
    @DisplayName("Should enforce role authorization and override unauthorized role with effective user role")
    void shouldEnforceRoleAuthorizationOnRoleRelevantArticles() {
        // Regular user requests super admin articles -> safely overridden to ROLE_USER with PUBLIC visibility only
        Page<SupportKnowledgeArticleEntity> page = new PageImpl<>(List.of(article1));
        when(articleRepository.searchPublishedForReader(isNull(), anySet(), any(Pageable.class)))
                .thenAnswer(inv -> {
                    Set<String> scopes = inv.getArgument(1);
                    // Must only contain PUBLIC for regularUser
                    assertTrue(scopes.contains("PUBLIC"));
                    assertFalse(scopes.contains("RESTRICTED_SPECIALISTS"));
                    return page;
                });

        Page<KnowledgeArticleDto> result = discoveryService.getRoleRelevantArticles(
                "ROLE_SUPER_ADMIN", PageRequest.of(0, 10), regularUser);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
    }

    @Test
    @DisplayName("Should search help articles respecting user's authorized visibility scopes")
    void shouldSearchHelpArticlesRespectingVisibilityScopes() {
        Page<SupportKnowledgeArticleEntity> page = new PageImpl<>(List.of(article1));
        when(articleRepository.searchPublishedForReaderWithCategory(eq("Escalation"), isNull(), anySet(), any(Pageable.class)))
                .thenReturn(page);

        Page<KnowledgeArticleDto> result = discoveryService.searchHelpArticles(
                "Escalation", null, PageRequest.of(0, 10), supportAgent);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("ART-SOP-ESCALATE-01", result.getContent().get(0).getArticleId());
    }

    @Test
    @DisplayName("Should create context mapping successfully")
    void shouldCreateContextMappingSuccessfully() {
        CreateContextMappingRequest request = CreateContextMappingRequest.builder()
                .mappingId("MAP-CTX-COMP-TEST-01")
                .contextId("COMPANY_SETTINGS")
                .articleId("ART-SOP-ESCALATE-01")
                .targetRole("ROLE_COMPANY_ADMIN")
                .priorityWeight(80)
                .description("Org config mapping")
                .build();

        when(mappingRepository.existsByMappingId("MAP-CTX-COMP-TEST-01")).thenReturn(false);
        when(articleRepository.findByArticleId("ART-SOP-ESCALATE-01")).thenReturn(Optional.of(article1));
        when(mappingRepository.save(any(SupportKnowledgeContextMappingEntity.class))).thenAnswer(inv -> {
            SupportKnowledgeContextMappingEntity e = inv.getArgument(0);
            e.setId(99L);
            e.setCreatedAt(LocalDateTime.now());
            return e;
        });

        ContextMappingDto created = discoveryService.createContextMapping(request, "admin-user");

        assertNotNull(created);
        assertEquals("MAP-CTX-COMP-TEST-01", created.getMappingId());
        assertEquals("COMPANY_SETTINGS", created.getContextId());
        assertEquals("ART-SOP-ESCALATE-01", created.getArticleId());
        assertEquals(80, created.getPriorityWeight());
        assertTrue(created.isActive());
        verify(mappingRepository, times(1)).save(any(SupportKnowledgeContextMappingEntity.class));
    }

    @Test
    @DisplayName("Should update context mapping and audit fields")
    void shouldUpdateContextMapping() {
        when(mappingRepository.findByMappingId("MAP-CTX-SOP-01")).thenReturn(Optional.of(mapping1));
        when(mappingRepository.save(any(SupportKnowledgeContextMappingEntity.class))).thenReturn(mapping1);

        UpdateContextMappingRequest updateReq = UpdateContextMappingRequest.builder()
                .priorityWeight(90)
                .description("Updated SOP mapping rationale")
                .build();

        ContextMappingDto updated = discoveryService.updateContextMapping("MAP-CTX-SOP-01", updateReq, "manager-user");

        assertNotNull(updated);
        assertEquals(90, mapping1.getPriorityWeight());
        assertEquals("Updated SOP mapping rationale", mapping1.getDescription());
        assertEquals("manager-user", mapping1.getUpdatedBy());
    }

    @Test
    @DisplayName("Should update context mapping active status")
    void shouldUpdateContextMappingStatus() {
        when(mappingRepository.findByMappingId("MAP-CTX-SOP-01")).thenReturn(Optional.of(mapping1));
        when(mappingRepository.save(any(SupportKnowledgeContextMappingEntity.class))).thenReturn(mapping1);

        ContextMappingDto toggled = discoveryService.updateContextMappingStatus("MAP-CTX-SOP-01", false, "admin-user");

        assertNotNull(toggled);
        assertFalse(mapping1.isActive());
        assertEquals("admin-user", mapping1.getUpdatedBy());
    }

    @Test
    @DisplayName("Should delete context mapping successfully")
    void shouldDeleteContextMapping() {
        when(mappingRepository.findByMappingId("MAP-CTX-SOP-01")).thenReturn(Optional.of(mapping1));

        discoveryService.deleteContextMapping("MAP-CTX-SOP-01", "admin-user");

        verify(mappingRepository, times(1)).delete(mapping1);
    }
}
