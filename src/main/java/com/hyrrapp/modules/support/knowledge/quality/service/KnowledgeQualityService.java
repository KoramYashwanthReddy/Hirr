package com.hyrrapp.modules.support.knowledge.quality.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.quality.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface KnowledgeQualityService {

    // 1. Article Feedback Collection & Moderation
    ArticleFeedbackDto submitFeedback(String articleId, SubmitArticleFeedbackRequest request, UserPrincipal user, String clientIp);

    ArticleFeedbackSummaryDto getArticleFeedbackSummary(String articleId);

    Page<ArticleFeedbackDto> listFeedback(String articleId, String reviewStatus, String category, Boolean isHelpful, Pageable pageable);

    ArticleFeedbackDto moderateFeedback(String feedbackId, ModerateFeedbackRequest request, String moderatorName);

    // 2. Knowledge Quality Audits & Findings
    Page<QualityAuditDto> listAudits(String articleId, String auditStatus, String auditorId, Pageable pageable);

    QualityAuditDto getAuditDetail(String auditId);

    QualityAuditDto createAudit(CreateQualityAuditRequest request, UserPrincipal user);

    QualityAuditDto updateAudit(String auditId, UpdateQualityAuditRequest request, UserPrincipal user);

    QualityAuditDto submitAudit(String auditId, UserPrincipal user);

    Page<QualityFindingDto> listFindings(String articleId, String auditId, String severity, String status, Pageable pageable);

    QualityFindingDto createFinding(CreateQualityFindingRequest request, UserPrincipal user);

    QualityFindingDto updateFindingStatus(String findingId, String status, String resolutionNotes, UserPrincipal user);

    // 3. Review Scheduling & Freshness
    Page<ReviewScheduleDto> listReviewSchedules(String status, Boolean isOverdue, Pageable pageable);

    ReviewScheduleDto getReviewSchedule(String articleId);

    ReviewScheduleDto updateReviewPolicy(String articleId, UpdateReviewPolicyRequest request, UserPrincipal user);

    void evaluateReviewFreshness();

    // 4. Transparent Quality Scoring Engine
    QualityScoreDto calculateQualityScore(String articleId);

    // 5. Content Gaps & Corrective Actions
    Page<ContentGapDto> listContentGaps(String category, String status, String priority, String query, Pageable pageable);

    ContentGapDto createOrIncrementContentGap(CreateContentGapRequest request, UserPrincipal user);

    ContentGapDto updateContentGapStatus(String gapId, String status, UserPrincipal user);

    Page<CorrectiveActionDto> listCorrectiveActions(String articleId, String status, String priority, String assignedOwner, String query, Pageable pageable);

    CorrectiveActionDto createCorrectiveAction(CreateCorrectiveActionRequest request, UserPrincipal user);

    CorrectiveActionDto updateCorrectiveAction(String actionId, UpdateCorrectiveActionRequest request, UserPrincipal user);

    // 6. Analytics & Dashboards
    KnowledgeQualityDashboardDto getDashboardOverview();

    ContentEffectivenessAnalyticsDto getEffectivenessAnalytics(String period, String context);
}

