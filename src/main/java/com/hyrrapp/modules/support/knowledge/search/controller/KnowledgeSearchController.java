package com.hyrrapp.modules.support.knowledge.search.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.search.dto.*;
import com.hyrrapp.modules.support.knowledge.search.service.ContextAwareHelpRecommendationService;
import com.hyrrapp.modules.support.knowledge.search.service.NaturalLanguageKnowledgeSearchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/knowledge")
@RequiredArgsConstructor
public class KnowledgeSearchController {

    private final NaturalLanguageKnowledgeSearchService searchService;
    private final ContextAwareHelpRecommendationService recommendationService;

    @PostMapping("/search")
    @PreAuthorize("@supportSecurity.canSearchKnowledgeBase()")
    public ResponseEntity<NaturalLanguageSearchResponse> searchArticles(
            @Valid @RequestBody NaturalLanguageSearchRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "ANONYMOUS";
        String userRole = resolveRole(principal);
        String companyId = "GLOBAL";

        NaturalLanguageSearchResponse response = searchService.searchArticles(request, userId, userRole, companyId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/recommendations")
    @PreAuthorize("@supportSecurity.canGetHelpRecommendations()")
    public ResponseEntity<ContextualRecommendationResponse> recommendArticles(
            @Valid @RequestBody ContextualRecommendationRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "ANONYMOUS";
        String userRole = resolveRole(principal);
        String companyId = "GLOBAL";

        ContextualRecommendationResponse response = recommendationService.recommendHelpArticles(request, userId, userRole, companyId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/recommendations/feedback")
    @PreAuthorize("@supportSecurity.canSubmitRecommendationFeedback()")
    public ResponseEntity<RecommendationFeedbackResponse> submitFeedback(
            @Valid @RequestBody SubmitRecommendationFeedbackRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "ANONYMOUS";
        String userRole = resolveRole(principal);
        String companyId = "GLOBAL";

        RecommendationFeedbackResponse response = recommendationService.submitFeedback(request, userId, userRole, companyId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/search/metrics")
    @PreAuthorize("@supportSecurity.canViewKnowledgeSearchMetrics()")
    public ResponseEntity<KnowledgeSearchMetricsResponse> getSearchMetrics() {
        return ResponseEntity.ok(recommendationService.getSearchMetrics());
    }

    private UserPrincipal resolvePrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            return (UserPrincipal) authentication.getPrincipal();
        }
        return null;
    }

    private String resolveRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null || principal.getAuthorities().isEmpty()) {
            return "ROLE_CANDIDATE";
        }
        return principal.getAuthorities().iterator().next().getAuthority();
    }
}

