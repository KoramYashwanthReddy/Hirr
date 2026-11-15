package com.hyrrapp.modules.support.knowledge.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.dto.*;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeGovernanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class KnowledgeGovernanceController {

    private final KnowledgeGovernanceService governanceService;

    // =========================================================================
    // 1. KNOWLEDGE CATEGORIES ENDPOINTS
    // =========================================================================

    @GetMapping("/api/v1/support/knowledge/categories")
    public ResponseEntity<List<KnowledgeCategoryDto>> getReaderCategories() {
        return ResponseEntity.ok(governanceService.listCategoriesTree(true));
    }

    @GetMapping("/api/v1/support/admin/knowledge/categories")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<List<KnowledgeCategoryDto>> getAdminCategoriesTree(
            @RequestParam(required = false, defaultValue = "false") boolean flat) {
        if (flat) {
            return ResponseEntity.ok(governanceService.listFlatCategories(false));
        }
        return ResponseEntity.ok(governanceService.listCategoriesTree(false));
    }

    @GetMapping("/api/v1/support/admin/knowledge/categories/{categoryId}")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<KnowledgeCategoryDto> getCategoryDetail(@PathVariable String categoryId) {
        return governanceService.getCategoryById(categoryId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/api/v1/support/admin/knowledge/categories")
    @PreAuthorize("@supportSecurity.canManageKnowledgeCategories()")
    public ResponseEntity<KnowledgeCategoryDto> createCategory(
            @Valid @RequestBody CreateKnowledgeCategoryRequest request,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        KnowledgeCategoryDto created = governanceService.createCategory(request, actorName);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/api/v1/support/admin/knowledge/categories/{categoryId}")
    @PreAuthorize("@supportSecurity.canManageKnowledgeCategories()")
    public ResponseEntity<KnowledgeCategoryDto> updateCategory(
            @PathVariable String categoryId,
            @Valid @RequestBody UpdateKnowledgeCategoryRequest request,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(governanceService.updateCategory(categoryId, request, actorName));
    }

    // =========================================================================
    // 2. ARTICLE VERSIONING & REVISION HISTORY ENDPOINTS
    // =========================================================================

    @GetMapping("/api/v1/support/admin/knowledge/articles/{articleId}/versions")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<Page<ArticleRevisionDto>> listArticleRevisions(
            @PathVariable String articleId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 50), Sort.by(Sort.Direction.DESC, "revisionNumber"));
        return ResponseEntity.ok(governanceService.listArticleRevisions(articleId, pageable));
    }

    @GetMapping("/api/v1/support/admin/knowledge/articles/{articleId}/versions/{revisionNumber}")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<ArticleRevisionDto> getArticleRevisionDetail(
            @PathVariable String articleId,
            @PathVariable int revisionNumber) {
        return governanceService.getArticleRevision(articleId, revisionNumber)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/api/v1/support/admin/knowledge/articles/{articleId}/versions/compare")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<ArticleRevisionComparisonDto> compareArticleRevisions(
            @PathVariable String articleId,
            @RequestParam int sourceRevision,
            @RequestParam int targetRevision) {
        return ResponseEntity.ok(governanceService.compareRevisions(articleId, sourceRevision, targetRevision));
    }

    @PostMapping("/api/v1/support/admin/knowledge/articles/{articleId}/versions/{revisionNumber}/restore")
    @PreAuthorize("@supportSecurity.canManageKnowledgeArticles()")
    public ResponseEntity<ArticleRevisionDto> restoreArticleRevision(
            @PathVariable String articleId,
            @PathVariable int revisionNumber,
            Authentication authentication) {
        String actorId = resolveActorId(authentication);
        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(governanceService.restoreRevision(articleId, revisionNumber, actorId, actorName));
    }

    // =========================================================================
    // 3. PUBLISHING APPROVAL WORKFLOW ENDPOINTS
    // =========================================================================

    @PostMapping("/api/v1/support/admin/knowledge/articles/{articleId}/approval-requests")
    @PreAuthorize("@supportSecurity.canManageKnowledgeArticles()")
    public ResponseEntity<ArticleApprovalRequestDto> submitApprovalRequest(
            @PathVariable String articleId,
            @Valid @RequestBody SubmitApprovalRequest request,
            Authentication authentication) {
        String actorId = resolveActorId(authentication);
        String actorName = resolveActorName(authentication);
        ArticleApprovalRequestDto created = governanceService.submitForApproval(articleId, request, actorId, actorName);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/v1/support/admin/knowledge/approval-requests")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<Page<ArticleApprovalRequestDto>> listApprovalRequests(
            @RequestParam(required = false) String state,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 50), Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(governanceService.listApprovalRequests(state, pageable));
    }

    @GetMapping("/api/v1/support/admin/knowledge/approval-requests/{requestId}")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<ArticleApprovalRequestDto> getApprovalRequestDetail(@PathVariable String requestId) {
        return governanceService.getApprovalRequest(requestId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/api/v1/support/admin/knowledge/approval-requests/{requestId}/approve")
    @PreAuthorize("@supportSecurity.canReviewKnowledgeApprovals()")
    public ResponseEntity<ArticleApprovalRequestDto> approveRequest(
            @PathVariable String requestId,
            @RequestBody(required = false) ReviewDecisionRequest decision,
            Authentication authentication) {
        String reviewerId = resolveActorId(authentication);
        String reviewerName = resolveActorName(authentication);
        boolean isSuperAdmin = isUserSuperAdmin(authentication);
        return ResponseEntity.ok(governanceService.approveRequest(requestId, decision, reviewerId, reviewerName, isSuperAdmin));
    }

    @PostMapping("/api/v1/support/admin/knowledge/approval-requests/{requestId}/reject")
    @PreAuthorize("@supportSecurity.canReviewKnowledgeApprovals()")
    public ResponseEntity<ArticleApprovalRequestDto> rejectRequest(
            @PathVariable String requestId,
            @RequestBody(required = false) ReviewDecisionRequest decision,
            Authentication authentication) {
        String reviewerId = resolveActorId(authentication);
        String reviewerName = resolveActorName(authentication);
        return ResponseEntity.ok(governanceService.rejectRequest(requestId, decision, reviewerId, reviewerName));
    }

    @PostMapping("/api/v1/support/admin/knowledge/approval-requests/{requestId}/withdraw")
    @PreAuthorize("@supportSecurity.canManageKnowledgeArticles()")
    public ResponseEntity<ArticleApprovalRequestDto> withdrawRequest(
            @PathVariable String requestId,
            Authentication authentication) {
        String actorId = resolveActorId(authentication);
        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(governanceService.withdrawRequest(requestId, actorId, actorName));
    }

    private String resolveActorId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal up) {
            return String.valueOf(up.getId());
        }
        return "SYSTEM";
    }

    private String resolveActorName(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal up) {
            return up.getEmail() != null ? up.getEmail() : up.getUsername();
        }
        return "admin@hyrrapp.com";
    }

    private boolean isUserSuperAdmin(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal up && up.getAuthorities() != null) {
            return up.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        }
        return false;
    }
}
