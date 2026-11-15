package com.hyrrapp.modules.support.knowledge.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.dto.*;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeBaseService;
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

@Slf4j
@RestController
@RequestMapping("/api/v1/support/admin/knowledge/articles")
@RequiredArgsConstructor
public class KnowledgeAdminController {

    private final KnowledgeBaseService knowledgeService;

    @GetMapping("/overview")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<KnowledgeBaseOverviewDto> getOverview(
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(knowledgeService.getOverview(companyScope));
    }

    @GetMapping
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<Page<KnowledgeArticleDto>> listManagementArticles(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String lifecycleState,
            @RequestParam(required = false) String visibilityScope,
            @RequestParam(required = false) String articleType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 100), Sort.by(Sort.Direction.DESC, "updatedAt"));
        return ResponseEntity.ok(knowledgeService.listManagementArticles(query, lifecycleState, visibilityScope, articleType, pageable));
    }

    @GetMapping("/{articleId}")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<KnowledgeArticleDto> getManagementArticleById(@PathVariable String articleId) {
        return knowledgeService.getManagementArticleById(articleId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("@supportSecurity.canManageKnowledgeArticles()")
    public ResponseEntity<KnowledgeArticleDto> createArticle(
            @Valid @RequestBody CreateKnowledgeArticleRequest request,
            Authentication authentication) {

        String actorId = resolveActorId(authentication);
        String actorName = resolveActorName(authentication);
        String userRole = resolveUserRole(authentication);

        KnowledgeArticleDto created = knowledgeService.createArticle(request, actorId, actorName, userRole);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{articleId}")
    @PreAuthorize("@supportSecurity.canManageKnowledgeArticles()")
    public ResponseEntity<KnowledgeArticleDto> updateArticle(
            @PathVariable String articleId,
            @Valid @RequestBody UpdateKnowledgeArticleRequest request,
            Authentication authentication) {

        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(knowledgeService.updateArticle(articleId, request, actorName));
    }

    @GetMapping("/{articleId}/preview")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<KnowledgeArticleDto> previewArticle(@PathVariable String articleId) {
        return ResponseEntity.ok(knowledgeService.previewArticle(articleId));
    }

    @PostMapping("/{articleId}/publish")
    @PreAuthorize("@supportSecurity.canPublishKnowledgeArticles()")
    public ResponseEntity<ArticleLifecycleOperationResultDto> publishArticle(
            @PathVariable String articleId,
            Authentication authentication) {

        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(knowledgeService.publishArticle(articleId, actorName));
    }

    @PostMapping("/{articleId}/unpublish")
    @PreAuthorize("@supportSecurity.canPublishKnowledgeArticles()")
    public ResponseEntity<ArticleLifecycleOperationResultDto> unpublishArticle(
            @PathVariable String articleId,
            Authentication authentication) {

        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(knowledgeService.unpublishArticle(articleId, actorName));
    }

    @PostMapping("/{articleId}/archive")
    @PreAuthorize("@supportSecurity.canPublishKnowledgeArticles()")
    public ResponseEntity<ArticleLifecycleOperationResultDto> archiveArticle(
            @PathVariable String articleId,
            Authentication authentication) {

        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(knowledgeService.archiveArticle(articleId, actorName));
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

    private String resolveUserRole(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal up && up.getAuthorities() != null) {
            return up.getAuthorities().stream()
                    .map(Object::toString)
                    .filter(r -> r.startsWith("ROLE_"))
                    .findFirst()
                    .orElse("ROLE_SUPPORT_AGENT");
        }
        return "ROLE_SUPPORT_ADMIN";
    }
}

