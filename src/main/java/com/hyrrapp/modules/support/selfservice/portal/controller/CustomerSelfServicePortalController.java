package com.hyrrapp.modules.support.selfservice.portal.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleRevisionEntity;
import com.hyrrapp.modules.support.knowledge.quality.dto.ArticleFeedbackDto;
import com.hyrrapp.modules.support.knowledge.quality.dto.SubmitArticleFeedbackRequest;
import com.hyrrapp.modules.support.selfservice.dto.*;
import com.hyrrapp.modules.support.selfservice.portal.dto.*;
import com.hyrrapp.modules.support.selfservice.portal.service.CustomerSelfServicePortalService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/self-service-portal")
@RequiredArgsConstructor
public class CustomerSelfServicePortalController {

    private final CustomerSelfServicePortalService portalService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<SelfServiceCatalogDto>> getCatalog() {
        return ResponseEntity.ok(ApiResponse.success(
                "Customer Self-Service Portal architecture catalog retrieved successfully",
                portalService.getCatalog()));
    }

    @GetMapping("/home")
    public ResponseEntity<ApiResponse<SelfServicePortalHomeDto>> getPortalHome(
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Customer Self-Service Portal home data retrieved successfully",
                portalService.getPortalHome(auth)));
    }

    @GetMapping("/articles/search")
    public ResponseEntity<ApiResponse<SelfServiceSearchResponseDto>> searchArticles(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String audience,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Permission-aware knowledge base search completed successfully",
                portalService.searchArticles(query, category, tag, audience, page, size, auth)));
    }

    @GetMapping("/articles/{identifier}")
    public ResponseEntity<ApiResponse<SelfServiceArticleDetailDto>> getArticleDetail(
            @PathVariable String identifier,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Knowledge article detail retrieved successfully",
                portalService.getArticleDetail(identifier, auth)));
    }

    @GetMapping("/articles/{articleId}/related")
    public ResponseEntity<ApiResponse<List<SelfServiceArticleDetailDto>>> getRelatedArticles(
            @PathVariable String articleId,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Related knowledge articles retrieved successfully",
                portalService.getRelatedArticles(articleId, auth)));
    }

    @PostMapping("/articles/{articleId}/feedback")
    @PreAuthorize("@supportSecurity.canSubmitSelfServiceMutation()")
    public ResponseEntity<ApiResponse<ArticleFeedbackDto>> submitArticleFeedback(
            @PathVariable String articleId,
            @Valid @RequestBody SubmitArticleFeedbackRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";
        return ResponseEntity.ok(ApiResponse.success(
                "Article helpfulness feedback recorded successfully",
                portalService.submitArticleFeedback(articleId, request, auth, clientIp)));
    }

    @GetMapping("/contextual-help")
    public ResponseEntity<ApiResponse<SelfServiceContextualHelpDto>> getContextualHelp(
            @RequestParam(defaultValue = "SUPPORT_TROUBLESHOOTING") String featureContext,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Contextual help recommendations retrieved successfully",
                portalService.getContextualHelp(featureContext, auth)));
    }

    @PostMapping("/troubleshooting/sessions")
    @PreAuthorize("@supportSecurity.canSubmitSelfServiceMutation()")
    public ResponseEntity<ApiResponse<TroubleshootingSessionDto>> startTroubleshootingSession(
            @Valid @RequestBody StartTroubleshootingSessionRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";
        return ResponseEntity.ok(ApiResponse.success(
                "Version-pinned guided troubleshooting session started",
                portalService.startVersionPinnedSession(request, auth, clientIp)));
    }

    @GetMapping("/troubleshooting/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<TroubleshootingSessionDto>> getTroubleshootingSession(
            @PathVariable String sessionId,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Guided troubleshooting session state retrieved",
                portalService.getVersionPinnedSession(sessionId, auth)));
    }

    @PostMapping("/troubleshooting/sessions/{sessionId}/answers")
    @PreAuthorize("@supportSecurity.canSubmitSelfServiceMutation()")
    public ResponseEntity<ApiResponse<TroubleshootingSessionDto>> submitTroubleshootingAnswer(
            @PathVariable String sessionId,
            @Valid @RequestBody SubmitSessionAnswerRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Diagnostic step answer processed against version-pinned flow",
                portalService.submitVersionPinnedAnswer(sessionId, request, auth)));
    }

    @PostMapping("/troubleshooting/sessions/{sessionId}/resolution")
    @PreAuthorize("@supportSecurity.canSubmitSelfServiceMutation()")
    public ResponseEntity<ApiResponse<TroubleshootingSessionDto>> recordTroubleshootingResolution(
            @PathVariable String sessionId,
            @Valid @RequestBody RecordResolutionRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "User-confirmed troubleshooting outcome recorded",
                portalService.recordSessionResolution(sessionId, request, auth)));
    }

    @PostMapping("/escalations")
    @PreAuthorize("@supportSecurity.canSubmitSelfServiceMutation()")
    public ResponseEntity<ApiResponse<SelfServiceEscalationResponseDto>> escalateToSupportTicket(
            @Valid @RequestBody SelfServiceEscalationRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";
        return ResponseEntity.ok(ApiResponse.success(
                "Self-service issue escalated to support ticket with full diagnostic context",
                portalService.escalateToSupportTicket(request, auth, clientIp)));
    }

    @GetMapping("/governance/articles")
    @PreAuthorize("@supportSecurity.canViewSelfServiceEffectiveness()")
    public ResponseEntity<ApiResponse<List<SelfServiceArticleDetailDto>>> listGovernanceArticles(
            @RequestParam(required = false) String lifecycleState,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Governance knowledge articles retrieved",
                portalService.listGovernanceArticles(lifecycleState, auth)));
    }

    @PostMapping("/governance/articles/lifecycle")
    @PreAuthorize("@supportSecurity.canManageSelfServiceContent()")
    public ResponseEntity<ApiResponse<SelfServiceArticleDetailDto>> manageArticleLifecycle(
            @Valid @RequestBody ArticleGovernanceLifecycleRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Article governance lifecycle action completed successfully",
                portalService.manageArticleLifecycle(request, auth)));
    }

    @GetMapping("/governance/articles/{articleId}/revisions")
    @PreAuthorize("@supportSecurity.canViewSelfServiceEffectiveness()")
    public ResponseEntity<ApiResponse<List<SupportKnowledgeArticleRevisionEntity>>> getArticleRevisions(
            @PathVariable String articleId,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Article immutable revision history retrieved",
                portalService.getArticleRevisions(articleId, auth)));
    }

    @GetMapping("/governance/effectiveness")
    @PreAuthorize("@supportSecurity.canViewSelfServiceEffectiveness()")
    public ResponseEntity<ApiResponse<SelfServiceEffectivenessReportDto>> getEffectivenessReport(
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        SelfServiceAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Self-service effectiveness report computed from real operational telemetry",
                portalService.getEffectivenessReport(auth)));
    }

    private SelfServiceAuthContext buildAuthContext(String companyScopeHeader, Authentication authentication) {
        String cleanScope = (companyScopeHeader != null && !companyScopeHeader.isBlank()) ? companyScopeHeader.trim() : null;
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return SelfServiceAuthContext.builder()
                    .userRole("ROLE_ANONYMOUS")
                    .companyId(cleanScope)
                    .authenticated(false)
                    .supportStaff(false)
                    .contentAdmin(false)
                    .auditor(false)
                    .build();
        }

        Set<String> roles = authentication.getAuthorities() != null
                ? authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .map(r -> r.toUpperCase(Locale.ROOT))
                        .collect(Collectors.toSet())
                : Set.of();

        String primaryRole = roles.stream().findFirst().orElse("ROLE_CANDIDATE");
        boolean isAuditor = (roles.contains("ROLE_SUPPORT_AUDITOR") || roles.contains("ROLE_SUPPORT_QUALITY_AUDITOR") || roles.contains("ROLE_AUDITOR"))
                && !roles.contains("ROLE_SUPER_ADMIN") && !roles.contains("ROLE_ADMIN");
        boolean isSupportStaff = roles.stream().anyMatch(r ->
                r.equals("ROLE_SUPER_ADMIN") || r.equals("ROLE_ADMIN")
                        || r.equals("ROLE_SUPPORT_ADMIN") || r.equals("ROLE_SUPPORT_MANAGER")
                        || r.equals("ROLE_SUPPORT_TEAM_LEAD") || r.equals("ROLE_SUPPORT_SPECIALIST")
                        || r.equals("ROLE_SUPPORT_AGENT") || r.equals("ROLE_TECHNICAL_SPECIALIST")
                        || r.equals("ROLE_BILLING_SUPPORT_SPECIALIST") || r.equals("ROLE_TRUST_SAFETY_SPECIALIST"));
        boolean isContentAdmin = roles.stream().anyMatch(r ->
                r.equals("ROLE_SUPER_ADMIN") || r.equals("ROLE_ADMIN")
                        || r.equals("ROLE_SUPPORT_ADMIN") || r.equals("ROLE_SUPPORT_MANAGER")
                        || r.equals("ROLE_KNOWLEDGE_MANAGER"));

        Long userId = null;
        String email = authentication.getName();
        String name = authentication.getName();
        if (authentication.getPrincipal() instanceof UserPrincipal up) {
            userId = up.getId();
            email = up.getEmail();
            name = ((up.getFirstName() != null ? up.getFirstName() : "") + " "
                    + (up.getLastName() != null ? up.getLastName() : "")).trim();
            if (name.isEmpty()) {
                name = email;
            }
        }

        return SelfServiceAuthContext.builder()
                .userId(userId)
                .userEmail(email)
                .userName(name)
                .userRole(primaryRole)
                .companyId(cleanScope)
                .authenticated(true)
                .supportStaff(isSupportStaff)
                .contentAdmin(isContentAdmin)
                .auditor(isAuditor)
                .build();
    }
}

