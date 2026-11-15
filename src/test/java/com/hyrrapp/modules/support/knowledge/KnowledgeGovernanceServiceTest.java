package com.hyrrapp.modules.support.knowledge;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.knowledge.dto.*;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeApprovalRequestEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleRevisionEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeCategoryEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeApprovalRequestRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRevisionRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeCategoryRepository;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeBaseService;
import com.hyrrapp.modules.support.knowledge.service.impl.KnowledgeGovernanceServiceImpl;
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

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KnowledgeGovernanceServiceTest {

    @Mock
    private SupportKnowledgeCategoryRepository categoryRepository;

    @Mock
    private SupportKnowledgeArticleRevisionRepository revisionRepository;

    @Mock
    private SupportKnowledgeApprovalRequestRepository approvalRequestRepository;

    @Mock
    private SupportKnowledgeArticleRepository articleRepository;

    @Mock
    private KnowledgeBaseService knowledgeBaseService;

    @InjectMocks
    private KnowledgeGovernanceServiceImpl governanceService;

    private SupportKnowledgeCategoryEntity catRoot;
    private SupportKnowledgeCategoryEntity catChild;
    private SupportKnowledgeArticleEntity article;
    private SupportKnowledgeArticleRevisionEntity rev1;
    private SupportKnowledgeArticleRevisionEntity rev2;
    private SupportKnowledgeApprovalRequestEntity approvalPending;

    @BeforeEach
    void setUp() {
        catRoot = SupportKnowledgeCategoryEntity.builder()
                .id(1L)
                .categoryId("CAT-SECURITY")
                .slug("security-guides")
                .name("Security & Access")
                .description("Identity and credentials")
                .parentCategoryId(null)
                .status("ACTIVE")
                .displayOrder(1)
                .scopeType("GLOBAL")
                .build();

        catChild = SupportKnowledgeCategoryEntity.builder()
                .id(2L)
                .categoryId("CAT-MFA")
                .slug("multi-factor-auth")
                .name("Multi-Factor Authentication")
                .description("TOTP and WebAuthn")
                .parentCategoryId("CAT-SECURITY")
                .status("ACTIVE")
                .displayOrder(10)
                .scopeType("GLOBAL")
                .build();

        article = SupportKnowledgeArticleEntity.builder()
                .id(10L)
                .articleId("ART-SEC-001")
                .slug("okta-sso-setup")
                .title("Okta SSO Configuration")
                .summary("Steps to configure SAML identity provider")
                .content("<p>Initial configuration steps</p>")
                .articleType("PROCEDURE_HOWTO")
                .lifecycleState("DRAFT")
                .visibilityScope("INTERNAL_SUPPORT")
                .primaryCategory("CAT-SECURITY")
                .build();

        rev1 = SupportKnowledgeArticleRevisionEntity.builder()
                .id(101L)
                .revisionId("REV-ART-SEC-001-001")
                .articleId("ART-SEC-001")
                .revisionNumber(1)
                .title("Okta SSO Configuration")
                .summary("Steps to configure SAML identity provider")
                .content("<p>Line 1: Setup identity provider\nLine 2: Upload XML metadata</p>")
                .articleType("PROCEDURE_HOWTO")
                .visibilityScope("INTERNAL_SUPPORT")
                .categoryId("CAT-SECURITY")
                .authorId("user-author-1")
                .authorName("Support Engineer")
                .createdAt(LocalDateTime.now().minusHours(2))
                .build();

        rev2 = SupportKnowledgeArticleRevisionEntity.builder()
                .id(102L)
                .revisionId("REV-ART-SEC-001-002")
                .articleId("ART-SEC-001")
                .revisionNumber(2)
                .title("Okta SSO Configuration Guide v2")
                .summary("Updated steps with OAuth2 PKCE details")
                .content("<p>Line 1: Setup identity provider\nLine 2: Upload XML metadata\nLine 3: Configure PKCE grant</p>")
                .articleType("PROCEDURE_HOWTO")
                .visibilityScope("PUBLIC")
                .categoryId("CAT-MFA")
                .authorId("user-author-2")
                .authorName("Security Specialist")
                .createdAt(LocalDateTime.now().minusHours(1))
                .build();

        approvalPending = SupportKnowledgeApprovalRequestEntity.builder()
                .id(201L)
                .requestId("APR-SEC-001-TEST")
                .articleId("ART-SEC-001")
                .revisionId("REV-ART-SEC-001-001")
                .revisionNumber(1)
                .requestingUserId("user-author-1")
                .requestingUserName("Support Engineer")
                .workflowState("PENDING_REVIEW")
                .assignedReviewerId("lead-reviewer-1")
                .reviewComments("Ready for review")
                .createdAt(LocalDateTime.now().minusMinutes(30))
                .build();
    }

    // =========================================================================
    // 1. KNOWLEDGE CATEGORY MANAGEMENT TESTS
    // =========================================================================

    @Test
    @DisplayName("Should list category hierarchy as nested tree")
    void shouldListCategoriesTree() {
        when(categoryRepository.findAllByOrderByDisplayOrderAsc())
                .thenReturn(List.of(catRoot, catChild));

        List<KnowledgeCategoryDto> tree = governanceService.listCategoriesTree(false);

        assertNotNull(tree);
        assertEquals(1, tree.size());
        KnowledgeCategoryDto root = tree.get(0);
        assertEquals("CAT-SECURITY", root.getCategoryId());
        assertNotNull(root.getChildren());
        assertEquals(1, root.getChildren().size());
        assertEquals("CAT-MFA", root.getChildren().get(0).getCategoryId());
    }

    @Test
    @DisplayName("Should create category successfully")
    void shouldCreateCategorySuccessfully() {
        CreateKnowledgeCategoryRequest req = CreateKnowledgeCategoryRequest.builder()
                .categoryId("CAT-API")
                .name("API Integrations")
                .description("REST API guides")
                .displayOrder(5)
                .build();

        when(categoryRepository.existsByCategoryId("CAT-API")).thenReturn(false);
        when(categoryRepository.existsBySlug(anyString())).thenReturn(false);
        when(categoryRepository.save(any(SupportKnowledgeCategoryEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        KnowledgeCategoryDto created = governanceService.createCategory(req, "admin@hyrrapp.com");

        assertNotNull(created);
        assertEquals("CAT-API", created.getCategoryId());
        assertEquals("API Integrations", created.getName());
        assertEquals("ACTIVE", created.getStatus());
        assertEquals(5, created.getDisplayOrder());
    }

    @Test
    @DisplayName("Should reject self-parent category reference on creation")
    void shouldRejectSelfParentOnCreate() {
        CreateKnowledgeCategoryRequest req = CreateKnowledgeCategoryRequest.builder()
                .categoryId("CAT-SELF")
                .name("Self Parent")
                .parentCategoryId("CAT-SELF")
                .build();

        when(categoryRepository.existsByCategoryId("CAT-SELF")).thenReturn(false);

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                governanceService.createCategory(req, "admin@hyrrapp.com"));
        assertTrue(ex.getMessage().contains("Category cannot be its own parent"));
    }

    @Test
    @DisplayName("Should detect and prevent cyclic ancestor loop on category update")
    void shouldDetectAndPreventCyclicAncestorLoopOnUpdate() {
        // Setup: catRoot is parent of catChild.
        // Attempting to set catChild as parent of catRoot creates cycle: Root -> Child -> Root.
        when(categoryRepository.findByCategoryId("CAT-SECURITY")).thenReturn(Optional.of(catRoot));
        when(categoryRepository.existsByCategoryId("CAT-MFA")).thenReturn(true);
        when(categoryRepository.findByCategoryId("CAT-MFA")).thenReturn(Optional.of(catChild));

        UpdateKnowledgeCategoryRequest updateReq = UpdateKnowledgeCategoryRequest.builder()
                .parentCategoryId("CAT-MFA")
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                governanceService.updateCategory("CAT-SECURITY", updateReq, "admin@hyrrapp.com"));

        assertTrue(ex.getMessage().contains("Circular reference detected"));
    }

    // =========================================================================
    // 2. ARTICLE REVISION & DIFF TESTS
    // =========================================================================

    @Test
    @DisplayName("Should record initial revision as revision 1 when no previous revisions exist")
    void shouldRecordInitialRevisionAsNumberOne() {
        when(articleRepository.findByArticleId("ART-SEC-001")).thenReturn(Optional.of(article));
        when(revisionRepository.findTopByArticleIdOrderByRevisionNumberDesc("ART-SEC-001"))
                .thenReturn(Optional.empty());
        when(revisionRepository.save(any(SupportKnowledgeArticleRevisionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ArticleRevisionDto rev = governanceService.recordRevision("ART-SEC-001", "Initial draft snapshot", "user-1", "Author");

        assertNotNull(rev);
        assertEquals(1, rev.getRevisionNumber());
        assertEquals("ART-SEC-001", rev.getArticleId());
        assertEquals("Okta SSO Configuration", rev.getTitle());
    }

    @Test
    @DisplayName("Should increment revision number sequentially")
    void shouldIncrementRevisionNumberSequentially() {
        when(articleRepository.findByArticleId("ART-SEC-001")).thenReturn(Optional.of(article));
        when(revisionRepository.findTopByArticleIdOrderByRevisionNumberDesc("ART-SEC-001"))
                .thenReturn(Optional.of(rev1));
        when(revisionRepository.save(any(SupportKnowledgeArticleRevisionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ArticleRevisionDto rev = governanceService.recordRevision("ART-SEC-001", "Update snapshot", "user-2", "Editor");

        assertNotNull(rev);
        assertEquals(2, rev.getRevisionNumber());
    }

    @Test
    @DisplayName("Should compare two revisions and detect field differences and content lines")
    void shouldCompareTwoRevisionsCorrectly() {
        when(revisionRepository.findByArticleIdAndRevisionNumber("ART-SEC-001", 1))
                .thenReturn(Optional.of(rev1));
        when(revisionRepository.findByArticleIdAndRevisionNumber("ART-SEC-001", 2))
                .thenReturn(Optional.of(rev2));

        ArticleRevisionComparisonDto diff = governanceService.compareRevisions("ART-SEC-001", 1, 2);

        assertNotNull(diff);
        assertTrue(diff.isTitleChanged());
        assertTrue(diff.isSummaryChanged());
        assertTrue(diff.isCategoryChanged());
        assertTrue(diff.isVisibilityChanged());
        assertNotNull(diff.getContentDiffLines());
        assertTrue(diff.getContentDiffLines().stream().anyMatch(l -> l.startsWith("+")));
    }

    @Test
    @DisplayName("Should restore previous revision as a newly incremented revision")
    void shouldRestorePreviousRevisionAsNewIncrementedRevision() {
        when(articleRepository.findByArticleId("ART-SEC-001")).thenReturn(Optional.of(article));
        when(revisionRepository.findByArticleIdAndRevisionNumber("ART-SEC-001", 1))
                .thenReturn(Optional.of(rev1));
        when(revisionRepository.findTopByArticleIdOrderByRevisionNumberDesc("ART-SEC-001"))
                .thenReturn(Optional.of(rev2));
        when(revisionRepository.save(any(SupportKnowledgeArticleRevisionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(articleRepository.save(any(SupportKnowledgeArticleEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ArticleRevisionDto restored = governanceService.restoreRevision("ART-SEC-001", 1, "user-restore", "Admin");

        assertNotNull(restored);
        assertEquals(3, restored.getRevisionNumber());
        assertEquals(1, restored.getRestoredFromRevision());
        verify(articleRepository).save(article);
        assertEquals("Okta SSO Configuration", article.getTitle());
    }

    // =========================================================================
    // 3. PUBLISHING APPROVAL WORKFLOW TESTS
    // =========================================================================

    @Test
    @DisplayName("Should submit approval request successfully pinning revision")
    void shouldSubmitApprovalRequestPinningRevision() {
        when(articleRepository.findByArticleId("ART-SEC-001")).thenReturn(Optional.of(article));
        when(approvalRequestRepository.existsByArticleIdAndWorkflowState("ART-SEC-001", "PENDING_REVIEW"))
                .thenReturn(false);
        when(revisionRepository.findByArticleIdAndRevisionNumber("ART-SEC-001", 1))
                .thenReturn(Optional.of(rev1));
        when(approvalRequestRepository.save(any(SupportKnowledgeApprovalRequestEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        SubmitApprovalRequest req = SubmitApprovalRequest.builder()
                .revisionNumber(1)
                .assignedReviewerId("lead-rev-1")
                .reviewNotes("Please review for publishing")
                .build();

        ArticleApprovalRequestDto dto = governanceService.submitForApproval("ART-SEC-001", req, "user-author-1", "Author Name");

        assertNotNull(dto);
        assertEquals("PENDING_REVIEW", dto.getWorkflowState());
        assertEquals(1, dto.getRevisionNumber());
        assertEquals("user-author-1", dto.getRequestingUserId());
    }

    @Test
    @DisplayName("Should deny duplicate pending approval request for same article")
    void shouldDenyDuplicatePendingApprovalRequest() {
        when(articleRepository.findByArticleId("ART-SEC-001")).thenReturn(Optional.of(article));
        when(approvalRequestRepository.existsByArticleIdAndWorkflowState("ART-SEC-001", "PENDING_REVIEW"))
                .thenReturn(true);

        SubmitApprovalRequest req = SubmitApprovalRequest.builder().revisionNumber(1).build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                governanceService.submitForApproval("ART-SEC-001", req, "user-1", "Author"));

        assertTrue(ex.getMessage().contains("already pending review"));
    }

    @Test
    @DisplayName("Separation of Duties: should prevent author from approving own request unless super admin")
    void shouldPreventAuthorFromApprovingOwnRequest() {
        when(approvalRequestRepository.findByRequestId("APR-SEC-001-TEST"))
                .thenReturn(Optional.of(approvalPending));

        ReviewDecisionRequest decision = ReviewDecisionRequest.builder()
                .comments("Self approval attempt")
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                governanceService.approveRequest("APR-SEC-001-TEST", decision, "user-author-1", "Support Engineer", false));

        assertTrue(ex.getMessage().toLowerCase().contains("separation of duties"));
    }

    @Test
    @DisplayName("Should allow different reviewer to approve request and publish article atomically")
    void shouldAllowDifferentReviewerToApproveAndPublishArticle() {
        when(approvalRequestRepository.findByRequestId("APR-SEC-001-TEST"))
                .thenReturn(Optional.of(approvalPending));
        when(revisionRepository.findByArticleIdAndRevisionNumber("ART-SEC-001", 1))
                .thenReturn(Optional.of(rev1));
        when(articleRepository.findByArticleId("ART-SEC-001")).thenReturn(Optional.of(article));
        when(approvalRequestRepository.save(any(SupportKnowledgeApprovalRequestEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(articleRepository.save(any(SupportKnowledgeArticleEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReviewDecisionRequest decision = ReviewDecisionRequest.builder()
                .comments("LGTM! High quality guide.")
                .build();

        ArticleApprovalRequestDto approved = governanceService.approveRequest(
                "APR-SEC-001-TEST", decision, "lead-reviewer-9", "Reviewer Lead", false);

        assertNotNull(approved);
        assertEquals("APPROVED", approved.getWorkflowState());
        assertEquals("lead-reviewer-9", approved.getDecisionMakerId());
        assertEquals("PUBLISHED", article.getLifecycleState());
        assertEquals("Reviewer Lead", article.getPublishedBy());
    }

    @Test
    @DisplayName("Should capture rejection reason and update state to REJECTED")
    void shouldRejectApprovalRequestWithReason() {
        when(approvalRequestRepository.findByRequestId("APR-SEC-001-TEST"))
                .thenReturn(Optional.of(approvalPending));
        when(approvalRequestRepository.save(any(SupportKnowledgeApprovalRequestEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReviewDecisionRequest decision = ReviewDecisionRequest.builder()
                .rejectionReason("Missing code snippet for SAML assertions")
                .comments("Please add curl examples.")
                .build();

        ArticleApprovalRequestDto rejected = governanceService.rejectRequest(
                "APR-SEC-001-TEST", decision, "lead-reviewer-9", "Reviewer Lead");

        assertNotNull(rejected);
        assertEquals("REJECTED", rejected.getWorkflowState());
        assertEquals("Missing code snippet for SAML assertions", rejected.getRejectionReason());
    }

    @Test
    @DisplayName("Should allow requestor to withdraw pending approval request")
    void shouldAllowRequestorToWithdrawPendingApproval() {
        when(approvalRequestRepository.findByRequestId("APR-SEC-001-TEST"))
                .thenReturn(Optional.of(approvalPending));
        when(approvalRequestRepository.save(any(SupportKnowledgeApprovalRequestEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ArticleApprovalRequestDto withdrawn = governanceService.withdrawRequest(
                "APR-SEC-001-TEST", "user-author-1", "Support Engineer");

        assertNotNull(withdrawn);
        assertEquals("WITHDRAWN", withdrawn.getWorkflowState());
    }
}
