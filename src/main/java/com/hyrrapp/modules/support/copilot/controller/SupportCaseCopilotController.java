package com.hyrrapp.modules.support.copilot.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.copilot.dto.*;
import com.hyrrapp.modules.support.copilot.service.SupportCaseCopilotService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/support")
@RequiredArgsConstructor
public class SupportCaseCopilotController {

    private final SupportCaseCopilotService copilotService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/copilot/catalog")
    public ResponseEntity<ApiResponse<CopilotCatalogDto>> getCatalog() {
        return ResponseEntity.ok(ApiResponse.success(
                "AI Case Copilot architecture catalog retrieved successfully",
                copilotService.getCatalog()));
    }

    @GetMapping("/copilot/usage")
    @PreAuthorize("@supportSecurity.canViewCopilotMetrics()")
    public ResponseEntity<ApiResponse<CopilotUsageMetricsDto>> getUsageMetrics(
            @RequestParam(required = false) String companyId,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(null, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "AI Case Copilot usage metrics retrieved successfully",
                copilotService.getUsageMetrics(companyId, auth)));
    }

    @GetMapping("/tickets/{ticketReference}/copilot/overview")
    @PreAuthorize("@supportSecurity.canUseCaseCopilot(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotWorkspaceOverviewDto>> getWorkspaceOverview(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "AI Case Copilot workspace overview retrieved successfully",
                copilotService.getWorkspaceOverview(ticketReference, auth)));
    }

    @GetMapping("/tickets/{ticketReference}/copilot/summary")
    @PreAuthorize("@supportSecurity.canUseCaseCopilot(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotSummaryDto>> getLatestSummary(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Latest ticket summary retrieved successfully",
                copilotService.getLatestSummary(ticketReference, auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/summary")
    @PreAuthorize("@supportSecurity.canGenerateCopilotArtifacts(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotSummaryDto>> generateSummary(
            @PathVariable String ticketReference,
            @RequestParam(defaultValue = "false") boolean forceRefresh,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Structured ticket summary generated successfully",
                copilotService.generateSummary(ticketReference, forceRefresh, auth)));
    }

    @GetMapping("/tickets/{ticketReference}/copilot/recommendations")
    @PreAuthorize("@supportSecurity.canUseCaseCopilot(#ticketReference)")
    public ResponseEntity<ApiResponse<List<CopilotRecommendationDto>>> getRecommendations(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Troubleshooting recommendations retrieved successfully",
                copilotService.getRecommendations(ticketReference, auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/recommendations")
    @PreAuthorize("@supportSecurity.canGenerateCopilotArtifacts(#ticketReference)")
    public ResponseEntity<ApiResponse<List<CopilotRecommendationDto>>> generateRecommendations(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Knowledge-grounded troubleshooting recommendations generated successfully",
                copilotService.generateRecommendations(ticketReference, auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/recommendations/{recommendationId}/decision")
    @PreAuthorize("@supportSecurity.canGenerateCopilotArtifacts(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotRecommendationDto>> decideRecommendation(
            @PathVariable String ticketReference,
            @PathVariable String recommendationId,
            @Valid @RequestBody RecommendationDecisionRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Recommendation decision recorded successfully",
                copilotService.decideRecommendation(ticketReference, recommendationId, request, auth)));
    }

    @GetMapping("/tickets/{ticketReference}/copilot/drafts")
    @PreAuthorize("@supportSecurity.canUseCaseCopilot(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotDraftDto>> getLatestDraft(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Latest response draft retrieved successfully",
                copilotService.getLatestDraft(ticketReference, auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/drafts")
    @PreAuthorize("@supportSecurity.canGenerateCopilotArtifacts(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotDraftDto>> generateDraft(
            @PathVariable String ticketReference,
            @Valid @RequestBody(required = false) GenerateDraftRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Customer response draft generated for human review",
                copilotService.generateDraft(ticketReference, request != null ? request : new GenerateDraftRequest(), auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/drafts/{draftId}/review")
    @PreAuthorize("@supportSecurity.canApproveCopilotDraft(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotDraftDto>> reviewDraft(
            @PathVariable String ticketReference,
            @PathVariable String draftId,
            @Valid @RequestBody ReviewDraftRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Draft review action processed successfully",
                copilotService.reviewDraft(ticketReference, draftId, request, auth)));
    }

    @GetMapping("/tickets/{ticketReference}/copilot/missing-info")
    @PreAuthorize("@supportSecurity.canUseCaseCopilot(#ticketReference)")
    public ResponseEntity<ApiResponse<List<CopilotMissingInfoDto>>> getMissingInfo(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Missing-information findings retrieved successfully",
                copilotService.getMissingInformation(ticketReference, auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/missing-info")
    @PreAuthorize("@supportSecurity.canGenerateCopilotArtifacts(#ticketReference)")
    public ResponseEntity<ApiResponse<List<CopilotMissingInfoDto>>> detectMissingInfo(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Missing-information detection completed successfully",
                copilotService.detectMissingInformation(ticketReference, auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/missing-info/{findingId}/dismiss")
    @PreAuthorize("@supportSecurity.canGenerateCopilotArtifacts(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotMissingInfoDto>> dismissMissingInfo(
            @PathVariable String ticketReference,
            @PathVariable String findingId,
            @Valid @RequestBody DismissMissingInfoRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Missing-information finding dismissed successfully",
                copilotService.dismissMissingInfo(ticketReference, findingId, request, auth)));
    }

    @GetMapping("/tickets/{ticketReference}/copilot/classification")
    @PreAuthorize("@supportSecurity.canUseCaseCopilot(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotClassificationDto>> getLatestClassification(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Latest classification recommendation retrieved successfully",
                copilotService.getLatestClassification(ticketReference, auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/classification")
    @PreAuthorize("@supportSecurity.canGenerateCopilotArtifacts(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotClassificationDto>> recommendClassification(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Ticket classification and priority recommendation generated for human review",
                copilotService.recommendClassification(ticketReference, auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/classification/{classificationId}/decision")
    @PreAuthorize("@supportSecurity.canGenerateCopilotArtifacts(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotClassificationDto>> decideClassification(
            @PathVariable String ticketReference,
            @PathVariable String classificationId,
            @Valid @RequestBody ClassificationDecisionRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Classification recommendation decision recorded successfully",
                copilotService.decideClassification(ticketReference, classificationId, request, auth)));
    }

    @GetMapping("/tickets/{ticketReference}/copilot/feedback")
    @PreAuthorize("@supportSecurity.canUseCaseCopilot(#ticketReference)")
    public ResponseEntity<ApiResponse<List<CopilotFeedbackDto>>> getFeedbackHistory(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Agent feedback history retrieved successfully",
                copilotService.getFeedbackHistory(ticketReference, auth)));
    }

    @PostMapping("/tickets/{ticketReference}/copilot/feedback")
    @PreAuthorize("@supportSecurity.canGenerateCopilotArtifacts(#ticketReference)")
    public ResponseEntity<ApiResponse<CopilotFeedbackDto>> submitFeedback(
            @PathVariable String ticketReference,
            @Valid @RequestBody SubmitCopilotFeedbackRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        CopilotAuthContext auth = buildAuthContext(ticketReference, companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Agent feedback recorded successfully",
                copilotService.submitFeedback(ticketReference, request, auth)));
    }

    private CopilotAuthContext buildAuthContext(String ticketReference, String companyScopeHeader, Authentication authentication) {
        Long userId = 1L;
        String email = "agent.sarah@hirrapp.com";
        String name = "Sarah Jenkins (Support Specialist)";
        String roles = "ROLE_SUPPORT_AGENT";

        if (authentication != null) {
            email = authentication.getName() != null ? authentication.getName() : email;
            name = email;
            if (authentication.getPrincipal() instanceof UserPrincipal up) {
                userId = up.getId();
                email = up.getEmail() != null ? up.getEmail() : up.getUsername();
            }
            if (authentication.getAuthorities() != null && !authentication.getAuthorities().isEmpty()) {
                roles = authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .collect(Collectors.joining(","));
            }
        }

        String resolvedScope = companyScopeHeader;
        if (resolvedScope == null || resolvedScope.isBlank()) {
            resolvedScope = supportSecurity != null ? supportSecurity.resolveUserCompanyScope(userId) : null;
        }
        if (resolvedScope == null || resolvedScope.isBlank()) {
            resolvedScope = "GLOBAL";
        }

        boolean canReadInternalNotes = ticketReference == null
                || supportSecurity == null
                || supportSecurity.canReadInternalNotes(ticketReference);

        boolean isAuditor = (roles.contains("ROLE_SUPPORT_AUDITOR") || roles.contains("ROLE_SUPPORT_QUALITY_AUDITOR"))
                && !roles.contains("ROLE_SUPER_ADMIN") && !roles.contains("ROLE_ADMIN");

        return CopilotAuthContext.builder()
                .userId(userId)
                .userEmail(email)
                .userName(name)
                .userRole(roles)
                .companyScope(resolvedScope)
                .canReadInternalNotes(canReadInternalNotes)
                .auditor(isAuditor)
                .build();
    }
}

