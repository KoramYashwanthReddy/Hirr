package com.hyrrapp.modules.support.reply.ai.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.reply.ai.dto.*;
import com.hyrrapp.modules.support.reply.ai.service.AgentAssistantOrchestrationService;
import com.hyrrapp.modules.support.reply.ai.service.AgentConversationSummarizationService;
import com.hyrrapp.modules.support.reply.ai.service.AgentReplyAssistanceService;
import com.hyrrapp.modules.support.reply.ai.service.AgentTroubleshootingRecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/tickets/{ticketReference}/ai")
@RequiredArgsConstructor
public class AgentAssistantController {

    private final AgentReplyAssistanceService replyService;
    private final AgentConversationSummarizationService summaryService;
    private final AgentTroubleshootingRecommendationService troubleshootingService;
    private final AgentAssistantOrchestrationService orchestrationService;

    // --- Reply Assistance ---
    @PostMapping("/reply-drafts")
    @PreAuthorize("@supportSecurity.canGenerateAiReplyDrafts()")
    public ResponseEntity<AiReplyDraftResponse> generateReplyDraft(
            @PathVariable String ticketReference,
            @Valid @RequestBody GenerateReplyDraftRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String role = resolveRole(principal);
        String companyScope = "GLOBAL";

        return ResponseEntity.ok(replyService.generateReplyDraft(ticketReference, request, userId, role, companyScope));
    }

    @GetMapping("/reply-drafts/latest")
    @PreAuthorize("@supportSecurity.canViewAiAssistantOverview()")
    public ResponseEntity<AiReplyDraftResponse> getLatestDraft(
            @PathVariable String ticketReference
    ) {
        return ResponseEntity.ok(replyService.getLatestDraft(ticketReference));
    }

    @PostMapping("/reply-drafts/{draftId}/insert")
    @PreAuthorize("@supportSecurity.canGenerateAiReplyDrafts()")
    public ResponseEntity<AiReplyDraftResponse> markDraftInserted(
            @PathVariable String ticketReference,
            @PathVariable String draftId,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String role = resolveRole(principal);

        return ResponseEntity.ok(replyService.markDraftInserted(ticketReference, draftId, userId, role));
    }

    @PostMapping("/reply-drafts/{draftId}/discard")
    @PreAuthorize("@supportSecurity.canGenerateAiReplyDrafts()")
    public ResponseEntity<AiReplyDraftResponse> discardDraft(
            @PathVariable String ticketReference,
            @PathVariable String draftId,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String role = resolveRole(principal);

        return ResponseEntity.ok(replyService.discardDraft(ticketReference, draftId, userId, role));
    }

    // --- Conversation Summarization ---
    @PostMapping("/summaries")
    @PreAuthorize("@supportSecurity.canGenerateAiConversationSummaries()")
    public ResponseEntity<AiConversationSummaryResponse> generateSummary(
            @PathVariable String ticketReference,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String role = resolveRole(principal);
        String companyScope = "GLOBAL";

        return ResponseEntity.ok(summaryService.generateSummary(ticketReference, userId, role, companyScope));
    }

    @GetMapping("/summaries/latest")
    @PreAuthorize("@supportSecurity.canViewAiAssistantOverview()")
    public ResponseEntity<AiConversationSummaryResponse> getLatestSummary(
            @PathVariable String ticketReference
    ) {
        return ResponseEntity.ok(summaryService.getLatestSummary(ticketReference));
    }

    // --- Troubleshooting Recommendations ---
    @PostMapping("/troubleshooting-recommendations")
    @PreAuthorize("@supportSecurity.canGenerateAiTroubleshootingRecs()")
    public ResponseEntity<List<AiTroubleshootingRecommendationResponse>> generateRecommendations(
            @PathVariable String ticketReference,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String role = resolveRole(principal);
        String companyScope = "GLOBAL";

        return ResponseEntity.ok(troubleshootingService.generateTroubleshootingRecommendations(ticketReference, userId, role, companyScope));
    }

    @GetMapping("/troubleshooting-recommendations")
    @PreAuthorize("@supportSecurity.canViewAiAssistantOverview()")
    public ResponseEntity<List<AiTroubleshootingRecommendationResponse>> getRecommendations(
            @PathVariable String ticketReference
    ) {
        return ResponseEntity.ok(troubleshootingService.getRecommendations(ticketReference));
    }

    @PostMapping("/troubleshooting-recommendations/{recommendationId}/decision")
    @PreAuthorize("@supportSecurity.canDecideAiTroubleshootingRecs()")
    public ResponseEntity<AiTroubleshootingRecommendationResponse> decideRecommendation(
            @PathVariable String ticketReference,
            @PathVariable String recommendationId,
            @Valid @RequestBody DecisionTroubleshootingRecommendationRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String role = resolveRole(principal);

        return ResponseEntity.ok(troubleshootingService.decideRecommendation(ticketReference, recommendationId, request, userId, role));
    }

    // --- Overview & Metrics ---
    @GetMapping("/overview")
    @PreAuthorize("@supportSecurity.canViewAiAssistantOverview()")
    public ResponseEntity<AgentAssistantOverviewResponse> getOverview(
            @PathVariable String ticketReference,
            Authentication authentication
    ) {
        UserPrincipal principal = resolvePrincipal(authentication);
        String userId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String role = resolveRole(principal);
        String companyScope = "GLOBAL";

        return ResponseEntity.ok(orchestrationService.getAssistantOverview(ticketReference, userId, role, companyScope));
    }

    @GetMapping("/metrics")
    @PreAuthorize("@supportSecurity.canViewAiAssistantOverview()")
    public ResponseEntity<AgentAssistantMetricsResponse> getMetrics() {
        return ResponseEntity.ok(orchestrationService.getAssistantMetrics());
    }

    private UserPrincipal resolvePrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            return (UserPrincipal) authentication.getPrincipal();
        }
        return null;
    }

    private String resolveRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null || principal.getAuthorities().isEmpty()) {
            return "ROLE_SUPPORT_AGENT";
        }
        return principal.getAuthorities().iterator().next().getAuthority();
    }
}

