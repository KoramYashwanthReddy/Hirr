package com.hyrrapp.modules.support.knowledge.quality.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.quality.dto.*;
import com.hyrrapp.modules.support.knowledge.quality.service.KnowledgeQualityService;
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
@RequestMapping("/api/v1/support/admin/knowledge/quality")
@RequiredArgsConstructor
public class KnowledgeQualityAdminController {

    private final KnowledgeQualityService qualityService;

    // =========================================================================
    // 1. Quality Dashboard Overview
    // =========================================================================

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<KnowledgeQualityDashboardDto> getDashboardOverview() {
        return ResponseEntity.ok(qualityService.getDashboardOverview());
    }

    // =========================================================================
    // 2. Feedback Moderation Queue
    // =========================================================================

    @GetMapping("/feedback")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<Page<ArticleFeedbackDto>> listFeedback(
            @RequestParam(required = false) String articleId,
            @RequestParam(required = false) String reviewStatus,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean isHelpful,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending());
        return ResponseEntity.ok(qualityService.listFeedback(articleId, reviewStatus, category, isHelpful, pageable));
    }

    @PatchMapping("/feedback/{feedbackId}/moderate")
    @PreAuthorize("@supportSecurity.canModerateFeedback()")
    public ResponseEntity<ArticleFeedbackDto> moderateFeedback(
            @PathVariable String feedbackId,
            @Valid @RequestBody ModerateFeedbackRequest request,
            Authentication authentication) {
        String moderatorName = resolveActorName(authentication);
        return ResponseEntity.ok(qualityService.moderateFeedback(feedbackId, request, moderatorName));
    }

    // =========================================================================
    // 3. Quality Audits & Findings
    // =========================================================================

    @GetMapping("/audits")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<Page<QualityAuditDto>> listAudits(
            @RequestParam(required = false) String articleId,
            @RequestParam(required = false) String auditStatus,
            @RequestParam(required = false) String auditorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending());
        return ResponseEntity.ok(qualityService.listAudits(articleId, auditStatus, auditorId, pageable));
    }

    @GetMapping("/audits/{auditId}")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<QualityAuditDto> getAuditDetail(@PathVariable String auditId) {
        return ResponseEntity.ok(qualityService.getAuditDetail(auditId));
    }

    @PostMapping("/audits")
    @PreAuthorize("@supportSecurity.canManageKnowledgeQualityAudits()")
    public ResponseEntity<QualityAuditDto> createAudit(
            @Valid @RequestBody CreateQualityAuditRequest request,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        QualityAuditDto created = qualityService.createAudit(request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/audits/{auditId}")
    @PreAuthorize("@supportSecurity.canManageKnowledgeQualityAudits()")
    public ResponseEntity<QualityAuditDto> updateAudit(
            @PathVariable String auditId,
            @Valid @RequestBody UpdateQualityAuditRequest request,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        return ResponseEntity.ok(qualityService.updateAudit(auditId, request, user));
    }

    @PostMapping("/audits/{auditId}/submit")
    @PreAuthorize("@supportSecurity.canManageKnowledgeQualityAudits()")
    public ResponseEntity<QualityAuditDto> submitAudit(
            @PathVariable String auditId,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        return ResponseEntity.ok(qualityService.submitAudit(auditId, user));
    }

    @GetMapping("/findings")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<Page<QualityFindingDto>> listFindings(
            @RequestParam(required = false) String articleId,
            @RequestParam(required = false) String auditId,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending());
        return ResponseEntity.ok(qualityService.listFindings(articleId, auditId, severity, status, pageable));
    }

    @PostMapping("/findings")
    @PreAuthorize("@supportSecurity.canManageKnowledgeQualityAudits()")
    public ResponseEntity<QualityFindingDto> createFinding(
            @Valid @RequestBody CreateQualityFindingRequest request,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        QualityFindingDto created = qualityService.createFinding(request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/findings/{findingId}/status")
    @PreAuthorize("@supportSecurity.canManageKnowledgeQualityAudits()")
    public ResponseEntity<QualityFindingDto> updateFindingStatus(
            @PathVariable String findingId,
            @RequestParam String status,
            @RequestParam(required = false) String resolutionNotes,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        return ResponseEntity.ok(qualityService.updateFindingStatus(findingId, status, resolutionNotes, user));
    }

    // =========================================================================
    // 4. Review Schedules & Freshness
    // =========================================================================

    @GetMapping("/reviews")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<Page<ReviewScheduleDto>> listReviewSchedules(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean isOverdue,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("nextReviewDueAt").ascending());
        return ResponseEntity.ok(qualityService.listReviewSchedules(status, isOverdue, pageable));
    }

    @GetMapping("/reviews/{articleId}")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<ReviewScheduleDto> getReviewSchedule(@PathVariable String articleId) {
        return ResponseEntity.ok(qualityService.getReviewSchedule(articleId));
    }

    @PutMapping("/reviews/{articleId}/policy")
    @PreAuthorize("@supportSecurity.canManageKnowledgeQualityAudits()")
    public ResponseEntity<ReviewScheduleDto> updateReviewPolicy(
            @PathVariable String articleId,
            @Valid @RequestBody UpdateReviewPolicyRequest request,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        return ResponseEntity.ok(qualityService.updateReviewPolicy(articleId, request, user));
    }

    @PostMapping("/reviews/evaluate")
    @PreAuthorize("@supportSecurity.canManageKnowledgeQualityAudits()")
    public ResponseEntity<Void> evaluateReviewFreshness() {
        qualityService.evaluateReviewFreshness();
        return ResponseEntity.ok().build();
    }

    // =========================================================================
    // 5. Transparent Quality Score Breakdown
    // =========================================================================

    @GetMapping("/articles/{articleId}/score")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<QualityScoreDto> getArticleQualityScore(@PathVariable String articleId) {
        return ResponseEntity.ok(qualityService.calculateQualityScore(articleId));
    }

    // =========================================================================
    // 6. Content Gaps & Corrective Actions
    // =========================================================================

    @GetMapping("/content-gaps")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<Page<ContentGapDto>> listContentGaps(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("lastObservedAt").descending());
        return ResponseEntity.ok(qualityService.listContentGaps(category, status, priority, query, pageable));
    }

    @PostMapping("/content-gaps")
    @PreAuthorize("@supportSecurity.canManageContentGapsAndActions()")
    public ResponseEntity<ContentGapDto> createContentGap(
            @Valid @RequestBody CreateContentGapRequest request,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        ContentGapDto created = qualityService.createOrIncrementContentGap(request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/content-gaps/{gapId}/status")
    @PreAuthorize("@supportSecurity.canManageContentGapsAndActions()")
    public ResponseEntity<ContentGapDto> updateContentGapStatus(
            @PathVariable String gapId,
            @RequestParam String status,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        return ResponseEntity.ok(qualityService.updateContentGapStatus(gapId, status, user));
    }

    @GetMapping("/corrective-actions")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<Page<CorrectiveActionDto>> listCorrectiveActions(
            @RequestParam(required = false) String articleId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String assignedOwner,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending());
        return ResponseEntity.ok(qualityService.listCorrectiveActions(articleId, status, priority, assignedOwner, query, pageable));
    }

    @PostMapping("/corrective-actions")
    @PreAuthorize("@supportSecurity.canManageContentGapsAndActions()")
    public ResponseEntity<CorrectiveActionDto> createCorrectiveAction(
            @Valid @RequestBody CreateCorrectiveActionRequest request,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        CorrectiveActionDto created = qualityService.createCorrectiveAction(request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/corrective-actions/{actionId}")
    @PreAuthorize("@supportSecurity.canManageContentGapsAndActions()")
    public ResponseEntity<CorrectiveActionDto> updateCorrectiveAction(
            @PathVariable String actionId,
            @Valid @RequestBody UpdateCorrectiveActionRequest request,
            Authentication authentication) {
        UserPrincipal user = resolvePrincipal(authentication);
        return ResponseEntity.ok(qualityService.updateCorrectiveAction(actionId, request, user));
    }

    // =========================================================================
    // 7. Effectiveness Analytics
    // =========================================================================

    @GetMapping("/analytics/effectiveness")
    @PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")
    public ResponseEntity<ContentEffectivenessAnalyticsDto> getEffectivenessAnalytics(
            @RequestParam(defaultValue = "30d") String period,
            @RequestParam(required = false) String context) {
        return ResponseEntity.ok(qualityService.getEffectivenessAnalytics(period, context));
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================

    private UserPrincipal resolvePrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            return (UserPrincipal) authentication.getPrincipal();
        }
        return null;
    }

    private String resolveActorName(Authentication authentication) {
        UserPrincipal principal = resolvePrincipal(authentication);
        if (principal != null) {
            return (principal.getFirstName() + " " + principal.getLastName()).trim();
        }
        return authentication != null ? authentication.getName() : "Quality Officer";
    }
}

