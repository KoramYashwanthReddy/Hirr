package com.hyrrapp.modules.support.knowledge.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.dto.KnowledgeArticleDto;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeBaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/knowledge/articles")
@RequiredArgsConstructor
public class KnowledgeReaderController {

    private final KnowledgeBaseService knowledgeService;

    @GetMapping
    public ResponseEntity<Page<KnowledgeArticleDto>> listPublishedArticles(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        String role = resolveUserRole(authentication);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 50), Sort.by(Sort.Direction.DESC, "publishedAt"));
        Page<KnowledgeArticleDto> result = knowledgeService.searchPublishedArticles(query, role, pageable);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{identifier}")
    public ResponseEntity<KnowledgeArticleDto> getPublishedArticle(
            @PathVariable String identifier,
            Authentication authentication) {

        String role = resolveUserRole(authentication);

        // Try lookup by slug or articleId
        return knowledgeService.getPublishedArticleBySlug(identifier, role)
                .or(() -> knowledgeService.getPublishedArticleById(identifier, role))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private String resolveUserRole(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getPrincipal().equals("anonymousUser")) {
            return "ROLE_ANONYMOUS";
        }
        if (authentication.getPrincipal() instanceof UserPrincipal up && up.getAuthorities() != null) {
            return up.getAuthorities().stream()
                    .map(Object::toString)
                    .filter(r -> r.startsWith("ROLE_"))
                    .findFirst()
                    .orElse("ROLE_USER");
        }
        return "ROLE_USER";
    }
}

