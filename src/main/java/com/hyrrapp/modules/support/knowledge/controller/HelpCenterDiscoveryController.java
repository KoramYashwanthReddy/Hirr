package com.hyrrapp.modules.support.knowledge.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.dto.ContextualDiscoveryResponseDto;
import com.hyrrapp.modules.support.knowledge.dto.HelpCenterLandingDto;
import com.hyrrapp.modules.support.knowledge.dto.KnowledgeArticleDto;
import com.hyrrapp.modules.support.knowledge.service.ContextualKnowledgeDiscoveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/knowledge")
@RequiredArgsConstructor
public class HelpCenterDiscoveryController {

    private final ContextualKnowledgeDiscoveryService discoveryService;

    @GetMapping("/help-center")
    public ResponseEntity<HelpCenterLandingDto> getHelpCenterLanding(Authentication authentication) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        return ResponseEntity.ok(discoveryService.getHelpCenterLanding(user));
    }

    @GetMapping("/contextual")
    public ResponseEntity<ContextualDiscoveryResponseDto> discoverContextual(
            @RequestParam String context,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false, defaultValue = "5") Integer limit,
            Authentication authentication) {

        UserPrincipal user = resolveUserPrincipal(authentication);
        return ResponseEntity.ok(discoveryService.discoverContextualArticles(context, topic, categoryId, limit, user));
    }

    @GetMapping("/role-relevant")
    public ResponseEntity<Page<KnowledgeArticleDto>> getRoleRelevant(
            @RequestParam(required = false) String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        UserPrincipal user = resolveUserPrincipal(authentication);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 50), Sort.by(Sort.Direction.DESC, "publishedAt"));
        return ResponseEntity.ok(discoveryService.getRoleRelevantArticles(role, pageable, user));
    }

    @GetMapping("/help-search")
    public ResponseEntity<Page<KnowledgeArticleDto>> searchHelp(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        UserPrincipal user = resolveUserPrincipal(authentication);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 50), Sort.by(Sort.Direction.DESC, "publishedAt"));
        return ResponseEntity.ok(discoveryService.searchHelpArticles(query, categoryId, pageable, user));
    }

    @GetMapping("/contexts")
    public ResponseEntity<Set<String>> getSupportedContexts() {
        return ResponseEntity.ok(discoveryService.getSupportedContexts());
    }

    private UserPrincipal resolveUserPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal up) {
            return up;
        }
        return null;
    }
}

