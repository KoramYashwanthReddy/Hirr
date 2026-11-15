package com.hyrrapp.modules.support.knowledge.quality.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.quality.dto.*;
import com.hyrrapp.modules.support.knowledge.quality.entity.*;
import com.hyrrapp.modules.support.knowledge.quality.repository.*;
import com.hyrrapp.modules.support.knowledge.quality.service.KnowledgeQualityService;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeQualityServiceImpl implements KnowledgeQualityService {

    private final SupportKnowledgeArticleFeedbackRepository feedbackRepository;
    private final SupportKnowledgeQualityAuditRepository auditRepository;
    private final SupportKnowledgeQualityFindingRepository findingRepository;
    private final SupportKnowledgeReviewScheduleRepository reviewScheduleRepository;
    private final SupportKnowledgeContentGapRepository contentGapRepository;
    private final SupportKnowledgeCorrectiveActionRepository correctiveActionRepository;
    private final SupportKnowledgeArticleRepository articleRepository;
    private final SupportTroubleshootingSessionRepository troubleshootingSessionRepository;
    private final ObjectMapper objectMapper;

    private static final Set<String> ALLOWED_FEEDBACK_CATEGORIES = Set.of(
            "HELPFUL", "NOT_HELPFUL", "OUTDATED_INFORMATION", "UNCLEAR_INSTRUCTIONS",
            "MISSING_INFORMATION", "INCORRECT_INFORMATION", "BROKEN_INSTRUCTIONS_OR_LINKS", "OTHER"
    );

    private static final Set<String> ALLOWED_FEEDBACK_STATUSES = Set.of(
            "NEW", "UNDER_REVIEW", "ACTION_REQUIRED", "RESOLVED", "DISMISSED"
    );

    private static final Set<String> ALLOWED_FINDING_SEVERITIES = Set.of(
            "LOW", "MEDIUM", "HIGH", "CRITICAL"
    );

    // =========================================================================
    // 1. ARTICLE FEEDBACK COLLECTION & MODERATION
    // =========================================================================

    @Override
    @Transactional
    public ArticleFeedbackDto submitFeedback(String articleId, SubmitArticleFeedbackRequest request, UserPrincipal user, String clientIp) {
        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        if (!"PUBLISHED".equalsIgnoreCase(article.getLifecycleState())) {
            throw new BadRequestException("Feedback can only be submitted on published knowledge articles");
        }

        String category = request.getCategory() != null ? request.getCategory().trim().toUpperCase() : "OTHER";
        if (!ALLOWED_FEEDBACK_CATEGORIES.contains(category)) {
            throw new BadRequestException("Invalid feedback category: " + request.getCategory());
        }

        boolean isHelpful = Boolean.TRUE.equals(request.getHelpful());
        String initialStatus = isHelpful ? "RESOLVED" : "NEW";

        SupportKnowledgeArticleFeedbackEntity feedbackEntity;

        if (user != null && user.getId() != null) {
            // Idempotency Policy: One active feedback record per authenticated user per article
            Optional<SupportKnowledgeArticleFeedbackEntity> existingOpt = feedbackRepository.findByArticleIdAndUserId(articleId, user.getId());
            if (existingOpt.isPresent()) {
                feedbackEntity = existingOpt.get();
                feedbackEntity.setHelpful(isHelpful);
                feedbackEntity.setFeedbackCategory(category);
                feedbackEntity.setCommentText(request.getComment());
                feedbackEntity.setReviewStatus(initialStatus);
                feedbackEntity.setClientIp(clientIp);
                log.info("Updated existing feedback {} for article {} by user {}", feedbackEntity.getFeedbackId(), articleId, user.getEmail());
            } else {
                feedbackEntity = SupportKnowledgeArticleFeedbackEntity.builder()
                        .feedbackId("FB-KNOW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .articleId(articleId)
                        .revisionNumber(1)
                        .userId(user.getId())
                        .userEmail(user.getEmail())
                        .userRole(user.getAuthorities().isEmpty() ? "ROLE_USER" : user.getAuthorities().iterator().next().getAuthority())
                        .isHelpful(isHelpful)
                        .feedbackCategory(category)
                        .commentText(request.getComment())
                        .reviewStatus(initialStatus)
                        .clientIp(clientIp)
                        .build();
            }
        } else {
            feedbackEntity = SupportKnowledgeArticleFeedbackEntity.builder()
                    .feedbackId("FB-KNOW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .articleId(articleId)
                    .revisionNumber(1)
                    .isHelpful(isHelpful)
                    .feedbackCategory(category)
                    .commentText(request.getComment())
                    .reviewStatus(initialStatus)
                    .clientIp(clientIp)
                    .build();
        }

        SupportKnowledgeArticleFeedbackEntity saved = feedbackRepository.save(feedbackEntity);

        // If repeated negative feedback on missing/outdated info, track signal into content gap detector
        if (!isHelpful && ("MISSING_INFORMATION".equals(category) || "OUTDATED_INFORMATION".equals(category))) {
            trackNegativeFeedbackSignal(article, category, request.getComment());
        }

        return mapFeedbackToDto(saved, article.getTitle());
    }

    @Override
    @Transactional(readOnly = true)
    public ArticleFeedbackSummaryDto getArticleFeedbackSummary(String articleId) {
        long total = feedbackRepository.countByArticleId(articleId);
        long helpful = feedbackRepository.countByArticleIdAndIsHelpfulTrue(articleId);
        long notHelpful = feedbackRepository.countByArticleIdAndIsHelpfulFalse(articleId);
        double percentage = total > 0 ? (helpful * 100.0) / total : 0.0;

        Map<String, Long> categoryCounts = new HashMap<>();
        List<Object[]> rows = feedbackRepository.countFeedbackByCategoryForArticle(articleId);
        for (Object[] r : rows) {
            String cat = (String) r[0];
            Long cnt = (Long) r[1];
            categoryCounts.put(cat, cnt);
        }

        return ArticleFeedbackSummaryDto.builder()
                .articleId(articleId)
                .totalFeedback(total)
                .helpfulCount(helpful)
                .notHelpfulCount(notHelpful)
                .helpfulnessPercentage(Math.round(percentage * 10.0) / 10.0)
                .categoryCounts(categoryCounts)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ArticleFeedbackDto> listFeedback(String articleId, String reviewStatus, String category, Boolean isHelpful, Pageable pageable) {
        String cleanArticleId = (articleId != null && !articleId.isBlank()) ? articleId.trim() : null;
        String cleanStatus = (reviewStatus != null && !reviewStatus.isBlank()) ? reviewStatus.trim().toUpperCase() : null;
        String cleanCat = (category != null && !category.isBlank()) ? category.trim().toUpperCase() : null;

        Page<SupportKnowledgeArticleFeedbackEntity> page = feedbackRepository.searchFeedback(cleanArticleId, cleanStatus, cleanCat, isHelpful, null, pageable);
        return page.map(f -> mapFeedbackToDto(f, null));
    }

    @Override
    @Transactional
    public ArticleFeedbackDto moderateFeedback(String feedbackId, ModerateFeedbackRequest request, String moderatorName) {
        SupportKnowledgeArticleFeedbackEntity feedback = feedbackRepository.findByFeedbackId(feedbackId)
                .orElseThrow(() -> new ResourceNotFoundException("ArticleFeedback", "feedbackId", feedbackId));

        String newStatus = request.getReviewStatus() != null ? request.getReviewStatus().trim().toUpperCase() : "RESOLVED";
        if (!ALLOWED_FEEDBACK_STATUSES.contains(newStatus)) {
            throw new BadRequestException("Invalid review status: " + request.getReviewStatus());
        }

        feedback.setReviewStatus(newStatus);
        feedback.setReviewedBy(moderatorName);
        feedback.setReviewedAt(LocalDateTime.now());
        if (request.getModerationNotes() != null) {
            feedback.setModerationNotes(request.getModerationNotes());
        }

        // If requested, create quality finding from feedback
        if (Boolean.TRUE.equals(request.getCreateFinding())) {
            String severity = request.getFindingSeverity() != null ? request.getFindingSeverity().toUpperCase() : "MEDIUM";
            SupportKnowledgeQualityFindingEntity finding = SupportKnowledgeQualityFindingEntity.builder()
                    .findingId("FND-FB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .auditId("AUD-MODERATED-" + feedbackId)
                    .articleId(feedback.getArticleId())
                    .revisionNumber(feedback.getRevisionNumber())
                    .findingCategory(feedback.getFeedbackCategory())
                    .severity(ALLOWED_FINDING_SEVERITIES.contains(severity) ? severity : "MEDIUM")
                    .description("Finding initiated via reader feedback: " + (feedback.getCommentText() != null ? feedback.getCommentText() : "Reader reported " + feedback.getFeedbackCategory()))
                    .evidenceReference("Feedback ID: " + feedback.getFeedbackId())
                    .recommendedAction(request.getRecommendedAction() != null ? request.getRecommendedAction() : "Review and correct reported issue.")
                    .status("OPEN")
                    .build();
            findingRepository.save(finding);
            log.info("Created quality finding {} from feedback {}", finding.getFindingId(), feedbackId);
        }

        SupportKnowledgeArticleFeedbackEntity saved = feedbackRepository.save(feedback);
        return mapFeedbackToDto(saved, null);
    }

    // =========================================================================
    // 2. KNOWLEDGE QUALITY AUDITS & FINDINGS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<QualityAuditDto> listAudits(String articleId, String auditStatus, String auditorId, Pageable pageable) {
        String cleanArticleId = (articleId != null && !articleId.isBlank()) ? articleId.trim() : null;
        String cleanStatus = (auditStatus != null && !auditStatus.isBlank()) ? auditStatus.trim().toUpperCase() : null;
        String cleanAuditor = (auditorId != null && !auditorId.isBlank()) ? auditorId.trim() : null;

        Page<SupportKnowledgeQualityAuditEntity> page = auditRepository.searchAudits(cleanArticleId, cleanStatus, cleanAuditor, pageable);
        return page.map(this::mapAuditToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public QualityAuditDto getAuditDetail(String auditId) {
        SupportKnowledgeQualityAuditEntity audit = auditRepository.findByAuditId(auditId)
                .orElseThrow(() -> new ResourceNotFoundException("QualityAudit", "auditId", auditId));
        return mapAuditToDto(audit);
    }

    @Override
    @Transactional
    public QualityAuditDto createAudit(CreateQualityAuditRequest request, UserPrincipal user) {
        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(request.getArticleId())
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", request.getArticleId()));

        String auditId = "AUD-KNOW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        List<AuditChecklistItemDto> checklist = request.getChecklist() != null ? request.getChecklist() : getDefaultChecklist();

        int score = calculateChecklistScore(checklist);
        boolean submit = request.isSubmitImmediately();

        LocalDateTime now = LocalDateTime.now();

        SupportKnowledgeQualityAuditEntity audit = SupportKnowledgeQualityAuditEntity.builder()
                .auditId(auditId)
                .articleId(article.getArticleId())
                .revisionNumber(request.getRevisionNumber() != null ? request.getRevisionNumber() : 1)
                .auditType(request.getAuditType() != null ? request.getAuditType() : "PERIODIC_REVIEW")
                .auditorId(user != null ? String.valueOf(user.getId()) : "SYSTEM_AUDITOR")
                .auditorName(user != null ? (user.getFirstName() + " " + user.getLastName()) : "Quality Auditor")
                .auditStatus(submit ? "COMPLETED" : "DRAFT")
                .checklistJson(serializeChecklist(checklist))
                .totalScore(score)
                .conclusionNotes(request.getConclusionNotes())
                .startedAt(now)
                .completedAt(submit ? now : null)
                .build();

        SupportKnowledgeQualityAuditEntity saved = auditRepository.save(audit);
        log.info("Created quality audit {} for article {} (status: {})", auditId, article.getArticleId(), saved.getAuditStatus());

        if (submit) {
            updateReviewScheduleOnAuditComplete(article.getArticleId(), auditId);
        }

        return mapAuditToDto(saved);
    }

    @Override
    @Transactional
    public QualityAuditDto updateAudit(String auditId, UpdateQualityAuditRequest request, UserPrincipal user) {
        SupportKnowledgeQualityAuditEntity audit = auditRepository.findByAuditId(auditId)
                .orElseThrow(() -> new ResourceNotFoundException("QualityAudit", "auditId", auditId));

        if ("COMPLETED".equalsIgnoreCase(audit.getAuditStatus())) {
            throw new BadRequestException("Completed audits cannot be modified directly; follow-up review is required.");
        }

        if (request.getChecklist() != null) {
            audit.setChecklistJson(serializeChecklist(request.getChecklist()));
            audit.setTotalScore(calculateChecklistScore(request.getChecklist()));
        }

        if (request.getConclusionNotes() != null) {
            audit.setConclusionNotes(request.getConclusionNotes());
        }

        if (request.isSubmit()) {
            audit.setAuditStatus("COMPLETED");
            audit.setCompletedAt(LocalDateTime.now());
            updateReviewScheduleOnAuditComplete(audit.getArticleId(), audit.getAuditId());
        }

        SupportKnowledgeQualityAuditEntity saved = auditRepository.save(audit);
        return mapAuditToDto(saved);
    }

    @Override
    @Transactional
    public QualityAuditDto submitAudit(String auditId, UserPrincipal user) {
        UpdateQualityAuditRequest req = UpdateQualityAuditRequest.builder()
                .submit(true)
                .build();
        return updateAudit(auditId, req, user);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<QualityFindingDto> listFindings(String articleId, String auditId, String severity, String status, Pageable pageable) {
        String cleanArticleId = (articleId != null && !articleId.isBlank()) ? articleId.trim() : null;
        String cleanAuditId = (auditId != null && !auditId.isBlank()) ? auditId.trim() : null;
        String cleanSeverity = (severity != null && !severity.isBlank()) ? severity.trim().toUpperCase() : null;
        String cleanStatus = (status != null && !status.isBlank()) ? status.trim().toUpperCase() : null;

        Page<SupportKnowledgeQualityFindingEntity> page = findingRepository.searchFindings(cleanArticleId, cleanAuditId, cleanSeverity, cleanStatus, pageable);
        return page.map(this::mapFindingToDto);
    }

    @Override
    @Transactional
    public QualityFindingDto createFinding(CreateQualityFindingRequest request, UserPrincipal user) {
        String findingId = "FND-KNOW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String severity = request.getSeverity() != null ? request.getSeverity().trim().toUpperCase() : "MEDIUM";
        if (!ALLOWED_FINDING_SEVERITIES.contains(severity)) {
            throw new BadRequestException("Invalid severity: " + request.getSeverity());
        }

        SupportKnowledgeQualityFindingEntity finding = SupportKnowledgeQualityFindingEntity.builder()
                .findingId(findingId)
                .auditId(request.getAuditId())
                .articleId(request.getArticleId())
                .revisionNumber(request.getRevisionNumber() != null ? request.getRevisionNumber() : 1)
                .findingCategory(request.getFindingCategory())
                .severity(severity)
                .description(request.getDescription())
                .evidenceReference(request.getEvidenceReference())
                .recommendedAction(request.getRecommendedAction())
                .status("OPEN")
                .build();

        SupportKnowledgeQualityFindingEntity saved = findingRepository.save(finding);
        log.info("Created quality finding {} for article {} (severity: {})", findingId, request.getArticleId(), severity);
        return mapFindingToDto(saved);
    }

    @Override
    @Transactional
    public QualityFindingDto updateFindingStatus(String findingId, String status, String resolutionNotes, UserPrincipal user) {
        SupportKnowledgeQualityFindingEntity finding = findingRepository.findByFindingId(findingId)
                .orElseThrow(() -> new ResourceNotFoundException("QualityFinding", "findingId", findingId));

        String newStatus = status != null ? status.trim().toUpperCase() : "RESOLVED";
        finding.setStatus(newStatus);
        if ("RESOLVED".equalsIgnoreCase(newStatus) || "DISMISSED".equalsIgnoreCase(newStatus)) {
            finding.setResolvedAt(LocalDateTime.now());
        }

        SupportKnowledgeQualityFindingEntity saved = findingRepository.save(finding);
        return mapFindingToDto(saved);
    }

    // =========================================================================
    // 3. REVIEW SCHEDULING & FRESHNESS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<ReviewScheduleDto> listReviewSchedules(String status, Boolean isOverdue, Pageable pageable) {
        String cleanStatus = (status != null && !status.isBlank()) ? status.trim().toUpperCase() : null;
        LocalDateTime now = LocalDateTime.now();

        Page<SupportKnowledgeReviewScheduleEntity> page = reviewScheduleRepository.searchReviewSchedules(cleanStatus, isOverdue, now, pageable);
        return page.map(this::mapReviewScheduleToDto);
    }

    @Override
    @Transactional
    public ReviewScheduleDto getReviewSchedule(String articleId) {
        LocalDateTime now = LocalDateTime.now();
        SupportKnowledgeReviewScheduleEntity schedule = reviewScheduleRepository.findByArticleId(articleId)
                .orElseGet(() -> {
                    // Create default review schedule if not present
                    SupportKnowledgeReviewScheduleEntity created = SupportKnowledgeReviewScheduleEntity.builder()
                            .scheduleId("SCH-KNOW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                            .articleId(articleId)
                            .reviewIntervalDays(90)
                            .nextReviewDueAt(now.plusDays(90))
                            .reviewStatus("CURRENT")
                            .build();
                    return reviewScheduleRepository.save(created);
                });

        return mapReviewScheduleToDto(schedule);
    }

    @Override
    @Transactional
    public ReviewScheduleDto updateReviewPolicy(String articleId, UpdateReviewPolicyRequest request, UserPrincipal user) {
        SupportKnowledgeReviewScheduleEntity schedule = reviewScheduleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("ReviewSchedule", "articleId", articleId));

        if (request.getReviewIntervalDays() > 0) {
            schedule.setReviewIntervalDays(request.getReviewIntervalDays());
            LocalDateTime base = schedule.getLastReviewedAt() != null ? schedule.getLastReviewedAt() : LocalDateTime.now();
            schedule.setNextReviewDueAt(base.plusDays(request.getReviewIntervalDays()));
        }

        if (request.getResponsibleTeam() != null && !request.getResponsibleTeam().isBlank()) {
            schedule.setResponsibleTeam(request.getResponsibleTeam().trim());
        }

        updateFreshnessState(schedule, LocalDateTime.now());
        SupportKnowledgeReviewScheduleEntity saved = reviewScheduleRepository.save(schedule);
        return mapReviewScheduleToDto(saved);
    }

    @Override
    @Transactional
    public void evaluateReviewFreshness() {
        LocalDateTime now = LocalDateTime.now();
        List<SupportKnowledgeReviewScheduleEntity> schedules = reviewScheduleRepository.findAll();
        for (SupportKnowledgeReviewScheduleEntity s : schedules) {
            updateFreshnessState(s, now);
            reviewScheduleRepository.save(s);
        }
    }

    private void updateFreshnessState(SupportKnowledgeReviewScheduleEntity schedule, LocalDateTime now) {
        if (schedule.getNextReviewDueAt().isBefore(now)) {
            schedule.setReviewStatus("OVERDUE");
        } else if (schedule.getNextReviewDueAt().isBefore(now.plusDays(14))) {
            schedule.setReviewStatus("DUE_SOON");
        } else {
            schedule.setReviewStatus("CURRENT");
        }
    }

    private void updateReviewScheduleOnAuditComplete(String articleId, String auditId) {
        LocalDateTime now = LocalDateTime.now();
        SupportKnowledgeReviewScheduleEntity schedule = reviewScheduleRepository.findByArticleId(articleId)
                .orElseGet(() -> SupportKnowledgeReviewScheduleEntity.builder()
                        .scheduleId("SCH-KNOW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .articleId(articleId)
                        .reviewIntervalDays(90)
                        .build());

        schedule.setLastReviewedAt(now);
        schedule.setLastAuditId(auditId);
        schedule.setNextReviewDueAt(now.plusDays(schedule.getReviewIntervalDays()));
        schedule.setReviewStatus("CURRENT");
        reviewScheduleRepository.save(schedule);
        log.info("Updated review schedule for article {} after audit {}", articleId, auditId);
    }

    // =========================================================================
    // 4. TRANSPARENT QUALITY SCORING ENGINE
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public QualityScoreDto calculateQualityScore(String articleId) {
        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        LocalDateTime now = LocalDateTime.now();

        // 1. Audit Component (0 - 40 points)
        Optional<SupportKnowledgeQualityAuditEntity> latestAuditOpt =
                auditRepository.findTopByArticleIdAndAuditStatusOrderByCompletedAtDesc(articleId, "COMPLETED");

        boolean hasAudit = latestAuditOpt.isPresent();
        int checklistScore = 0;
        if (hasAudit) {
            int rawAuditScore = latestAuditOpt.get().getTotalScore(); // 0 - 100
            checklistScore = (int) Math.round((rawAuditScore * 40.0) / 100.0);
        }

        // 2. Reader Feedback Helpfulness Component (0 - 30 points)
        long totalFeedback = feedbackRepository.countByArticleId(articleId);
        long helpfulCount = feedbackRepository.countByArticleIdAndIsHelpfulTrue(articleId);
        boolean hasFeedback = totalFeedback > 0;
        int helpfulnessScore = 15; // Neutral baseline if no feedback
        if (hasFeedback) {
            double helpfulRatio = (helpfulCount * 1.0) / totalFeedback;
            helpfulnessScore = (int) Math.round(helpfulRatio * 30.0);
        }

        // 3. Review Freshness Component (0 - 20 points)
        Optional<SupportKnowledgeReviewScheduleEntity> scheduleOpt = reviewScheduleRepository.findByArticleId(articleId);
        boolean isOverdue = false;
        int freshnessScore = 20;
        if (scheduleOpt.isPresent()) {
            SupportKnowledgeReviewScheduleEntity s = scheduleOpt.get();
            if (s.getNextReviewDueAt().isBefore(now)) {
                isOverdue = true;
                freshnessScore = 0; // Overdue review penalty
            } else if (s.getNextReviewDueAt().isBefore(now.plusDays(14))) {
                freshnessScore = 12; // Due soon
            }
        }

        // 4. Open Finding Deductions
        List<SupportKnowledgeQualityFindingEntity> openFindings = findingRepository.findByArticleIdAndStatus(articleId, "OPEN");
        int findingPenalty = 0;
        boolean hasCritical = false;
        for (SupportKnowledgeQualityFindingEntity f : openFindings) {
            if ("CRITICAL".equalsIgnoreCase(f.getSeverity())) {
                findingPenalty += 25;
                hasCritical = true;
            } else if ("HIGH".equalsIgnoreCase(f.getSeverity())) {
                findingPenalty += 15;
            } else if ("MEDIUM".equalsIgnoreCase(f.getSeverity())) {
                findingPenalty += 5;
            } else {
                findingPenalty += 2;
            }
        }
        findingPenalty = Math.min(findingPenalty, 40); // Cap max penalty to 40

        boolean insufficientEvidence = !hasAudit && !hasFeedback;

        int overallScore = Math.max(0, Math.min(100, (checklistScore + helpfulnessScore + freshnessScore - findingPenalty)));

        String qualityStatus;
        if (insufficientEvidence) {
            qualityStatus = "INSUFFICIENT_EVIDENCE";
        } else if (hasCritical || overallScore < 50) {
            qualityStatus = "POOR";
        } else if (overallScore < 70) {
            qualityStatus = "NEEDS_IMPROVEMENT";
        } else if (overallScore < 85) {
            qualityStatus = "GOOD";
        } else {
            qualityStatus = "EXCELLENT";
        }

        String limitations = null;
        if (insufficientEvidence) {
            limitations = "Insufficient evidence: Article has no completed quality audit and zero reader feedback records.";
        } else if (!hasAudit) {
            limitations = "Article has received reader feedback but has not undergone a formal completed quality audit.";
        } else if (!hasFeedback) {
            limitations = "Quality score based on audit inspection; no reader feedback submitted yet.";
        }

        return QualityScoreDto.builder()
                .articleId(articleId)
                .articleTitle(article.getTitle())
                .overallScore(overallScore)
                .qualityStatus(qualityStatus)
                .policyVersion("v1.0")
                .checklistScore(checklistScore)
                .helpfulnessScore(helpfulnessScore)
                .freshnessScore(freshnessScore)
                .findingPenalty(findingPenalty)
                .openFindingsCount(openFindings.size())
                .hasCriticalFindings(hasCritical)
                .isReviewOverdue(isOverdue)
                .hasInsufficientEvidence(insufficientEvidence)
                .limitationsDisclaimer(limitations)
                .calculatedAt(now)
                .build();
    }

    // =========================================================================
    // 5. CONTENT GAPS & CORRECTIVE ACTIONS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<ContentGapDto> listContentGaps(String category, String status, String priority, String query, Pageable pageable) {
        String cleanCategory = (category != null && !category.isBlank()) ? category.trim().toUpperCase() : null;
        String cleanStatus = (status != null && !status.isBlank()) ? status.trim().toUpperCase() : null;
        String cleanPriority = (priority != null && !priority.isBlank()) ? priority.trim().toUpperCase() : null;
        String cleanQuery = (query != null && !query.isBlank()) ? query.trim() : null;

        Page<SupportKnowledgeContentGapEntity> page = contentGapRepository.searchGaps(cleanCategory, cleanStatus, cleanPriority, cleanQuery, pageable);
        return page.map(this::mapGapToDto);
    }

    @Override
    @Transactional
    public ContentGapDto createOrIncrementContentGap(CreateContentGapRequest request, UserPrincipal user) {
        String groupingKey = generateGapGroupingKey(request);

        Optional<SupportKnowledgeContentGapEntity> existingOpt = contentGapRepository.findByGroupingKey(groupingKey);
        SupportKnowledgeContentGapEntity gap;

        if (existingOpt.isPresent()) {
            gap = existingOpt.get();
            gap.setOccurrenceCount(gap.getOccurrenceCount() + 1);
            gap.setLastObservedAt(LocalDateTime.now());
            if ("RESOLVED".equalsIgnoreCase(gap.getStatus()) || "DISMISSED".equalsIgnoreCase(gap.getStatus())) {
                gap.setStatus("OPEN"); // Reopen if recurrent
            }
            log.info("Incremented occurrence count for content gap {}", gap.getGapId());
        } else {
            gap = SupportKnowledgeContentGapEntity.builder()
                    .gapId("GAP-KNOW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .groupingKey(groupingKey)
                    .gapCategory(request.getGapCategory().toUpperCase())
                    .topicTitle(request.getTopicTitle())
                    .contextId(request.getContextId())
                    .issueType(request.getIssueType())
                    .relatedArticleId(request.getRelatedArticleId())
                    .relatedFlowId(request.getRelatedFlowId())
                    .evidenceSummary(request.getEvidenceSummary())
                    .occurrenceCount(1)
                    .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "MEDIUM")
                    .status("OPEN")
                    .assignedOwner(request.getAssignedOwner())
                    .build();
            log.info("Created new content gap {}", gap.getGapId());
        }

        SupportKnowledgeContentGapEntity saved = contentGapRepository.save(gap);
        return mapGapToDto(saved);
    }

    @Override
    @Transactional
    public ContentGapDto updateContentGapStatus(String gapId, String status, UserPrincipal user) {
        SupportKnowledgeContentGapEntity gap = contentGapRepository.findByGapId(gapId)
                .orElseThrow(() -> new ResourceNotFoundException("ContentGap", "gapId", gapId));

        String newStatus = status != null ? status.trim().toUpperCase() : "RESOLVED";
        gap.setStatus(newStatus);
        if ("RESOLVED".equalsIgnoreCase(newStatus) || "DISMISSED".equalsIgnoreCase(newStatus)) {
            gap.setResolvedAt(LocalDateTime.now());
        }

        SupportKnowledgeContentGapEntity saved = contentGapRepository.save(gap);
        return mapGapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CorrectiveActionDto> listCorrectiveActions(String articleId, String status, String priority, String assignedOwner, String query, Pageable pageable) {
        String cleanArticleId = (articleId != null && !articleId.isBlank()) ? articleId.trim() : null;
        String cleanStatus = (status != null && !status.isBlank()) ? status.trim().toUpperCase() : null;
        String cleanPriority = (priority != null && !priority.isBlank()) ? priority.trim().toUpperCase() : null;
        String cleanOwner = (assignedOwner != null && !assignedOwner.isBlank()) ? assignedOwner.trim() : null;
        String cleanQuery = (query != null && !query.isBlank()) ? query.trim() : null;

        Page<SupportKnowledgeCorrectiveActionEntity> page = correctiveActionRepository.searchActions(cleanArticleId, cleanStatus, cleanPriority, cleanOwner, cleanQuery, pageable);
        return page.map(this::mapActionToDto);
    }

    @Override
    @Transactional
    public CorrectiveActionDto createCorrectiveAction(CreateCorrectiveActionRequest request, UserPrincipal user) {
        String actionId = "ACT-KNOW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        SupportKnowledgeCorrectiveActionEntity action = SupportKnowledgeCorrectiveActionEntity.builder()
                .actionId(actionId)
                .title(request.getTitle())
                .description(request.getDescription())
                .sourceType(request.getSourceType().toUpperCase())
                .sourceId(request.getSourceId())
                .articleId(request.getArticleId())
                .assignedOwner(request.getAssignedOwner())
                .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "MEDIUM")
                .dueDate(request.getDueDate())
                .status("OPEN")
                .build();

        SupportKnowledgeCorrectiveActionEntity saved = correctiveActionRepository.save(action);
        log.info("Created corrective action {} for source {}:{}", actionId, request.getSourceType(), request.getSourceId());
        return mapActionToDto(saved);
    }

    @Override
    @Transactional
    public CorrectiveActionDto updateCorrectiveAction(String actionId, UpdateCorrectiveActionRequest request, UserPrincipal user) {
        SupportKnowledgeCorrectiveActionEntity action = correctiveActionRepository.findByActionId(actionId)
                .orElseThrow(() -> new ResourceNotFoundException("CorrectiveAction", "actionId", actionId));

        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            action.setStatus(request.getStatus().trim().toUpperCase());
            if ("COMPLETED".equalsIgnoreCase(action.getStatus())) {
                action.setCompletedAt(LocalDateTime.now());
            }
        }

        if (request.getResolutionNotes() != null) {
            action.setResolutionNotes(request.getResolutionNotes());
        }

        if (Boolean.TRUE.equals(request.getVerified())) {
            action.setVerifiedBy(user != null ? (user.getFirstName() + " " + user.getLastName()) : "Support Lead");
            action.setVerifiedAt(LocalDateTime.now());
        }

        SupportKnowledgeCorrectiveActionEntity saved = correctiveActionRepository.save(action);
        return mapActionToDto(saved);
    }

    // =========================================================================
    // 6. ANALYTICS & DASHBOARDS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public KnowledgeQualityDashboardDto getDashboardOverview() {
        long totalArticles = articleRepository.count();
        LocalDateTime now = LocalDateTime.now();

        long overdueCount = reviewScheduleRepository.countOverdueReviews(now);
        long dueSoonCount = reviewScheduleRepository.countDueSoonReviews(now, now.plusDays(14));
        long openFindings = findingRepository.countByStatus("OPEN");
        long criticalFindings = findingRepository.countBySeverityAndStatus("CRITICAL", "OPEN");
        long newFeedback = feedbackRepository.countByReviewStatus("NEW");
        long openGaps = contentGapRepository.countByStatus("OPEN");
        long openActions = correctiveActionRepository.countByStatus("OPEN");

        // Calculate sample quality scores across published articles
        List<SupportKnowledgeArticleEntity> publishedArticles = articleRepository.findAll().stream()
                .filter(a -> "PUBLISHED".equalsIgnoreCase(a.getLifecycleState()))
                .limit(20)
                .collect(Collectors.toList());

        List<QualityScoreDto> scores = publishedArticles.stream()
                .map(a -> calculateQualityScore(a.getArticleId()))
                .sorted(Comparator.comparingInt(QualityScoreDto::getOverallScore))
                .collect(Collectors.toList());

        double avgScore = scores.stream().mapToInt(QualityScoreDto::getOverallScore).average().orElse(0.0);

        Map<String, Long> distribution = scores.stream()
                .collect(Collectors.groupingBy(QualityScoreDto::getQualityStatus, Collectors.counting()));

        // Module 59 troubleshooting deflection metrics integration
        long totalTsSessions = troubleshootingSessionRepository.count();
        long resolvedTsSessions = troubleshootingSessionRepository.countByFinalOutcome("RESOLVED");
        double tsRate = totalTsSessions > 0 ? (resolvedTsSessions * 100.0) / totalTsSessions : 0.0;

        return KnowledgeQualityDashboardDto.builder()
                .totalEligibleArticles(totalArticles)
                .articlesDueSoon(dueSoonCount)
                .articlesOverdue(overdueCount)
                .openFindingsCount(openFindings)
                .criticalFindingsCount(criticalFindings)
                .newFeedbackCount(newFeedback)
                .openGapsCount(openGaps)
                .openActionsCount(openActions)
                .averageQualityScore(Math.round(avgScore * 10.0) / 10.0)
                .totalTroubleshootingSessions(totalTsSessions)
                .confirmedTroubleshootingResolutions(resolvedTsSessions)
                .troubleshootingDeflectionRate(Math.round(tsRate * 10.0) / 10.0)
                .qualityStatusDistribution(distribution)
                .lowestScoringArticles(scores.stream().limit(5).collect(Collectors.toList()))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ContentEffectivenessAnalyticsDto getEffectivenessAnalytics(String period, String context) {
        String cleanPeriod = (period != null && !period.isBlank()) ? period.trim().toLowerCase() : "30d";

        long totalFeedback = feedbackRepository.count();
        long helpful = feedbackRepository.countByReviewStatus("RESOLVED");
        long notHelpful = feedbackRepository.countByReviewStatus("NEW") + feedbackRepository.countByReviewStatus("ACTION_REQUIRED");

        double helpfulRate = totalFeedback > 0 ? (helpful * 100.0) / totalFeedback : 0.0;

        long tsSessions = troubleshootingSessionRepository.count();
        long tsResolved = troubleshootingSessionRepository.countByFinalOutcome("RESOLVED");
        long tsEscalated = troubleshootingSessionRepository.countBySessionStatus("ESCALATED");
        double tsDeflection = tsSessions > 0 ? (tsResolved * 100.0) / tsSessions : 0.0;

        List<SupportKnowledgeArticleEntity> sampleArticles = articleRepository.findAll().stream().limit(10).toList();

        List<ContentEffectivenessAnalyticsDto.ArticleEffectivenessItemDto> items = sampleArticles.stream().map(a -> {
            QualityScoreDto score = calculateQualityScore(a.getArticleId());
            ArticleFeedbackSummaryDto fbSummary = getArticleFeedbackSummary(a.getArticleId());
            return ContentEffectivenessAnalyticsDto.ArticleEffectivenessItemDto.builder()
                    .articleId(a.getArticleId())
                    .title(a.getTitle())
                    .category(a.getPrimaryCategory())
                    .viewCount(a.getViewCount())
                    .feedbackCount(fbSummary.getTotalFeedback())
                    .helpfulCount(fbSummary.getHelpfulCount())
                    .helpfulnessRate(fbSummary.getHelpfulnessPercentage())
                    .qualityScore(score.getOverallScore())
                    .primaryDefectSignal(score.isReviewOverdue() ? "OVERDUE_REVIEW" : score.isHasCriticalFindings() ? "CRITICAL_FINDING" : "NORMAL")
                    .build();
        }).collect(Collectors.toList());

        List<ContentEffectivenessAnalyticsDto.ArticleEffectivenessItemDto> top = items.stream()
                .sorted(Comparator.comparingInt(ContentEffectivenessAnalyticsDto.ArticleEffectivenessItemDto::getQualityScore).reversed())
                .limit(5)
                .collect(Collectors.toList());

        List<ContentEffectivenessAnalyticsDto.ArticleEffectivenessItemDto> attention = items.stream()
                .sorted(Comparator.comparingInt(ContentEffectivenessAnalyticsDto.ArticleEffectivenessItemDto::getQualityScore))
                .limit(5)
                .collect(Collectors.toList());

        return ContentEffectivenessAnalyticsDto.builder()
                .period(cleanPeriod)
                .totalArticleViews(sampleArticles.stream().mapToInt(SupportKnowledgeArticleEntity::getViewCount).sum())
                .totalFeedbackSubmissions(totalFeedback)
                .helpfulFeedbackCount(helpful)
                .notHelpfulFeedbackCount(notHelpful)
                .overallHelpfulnessRate(Math.round(helpfulRate * 10.0) / 10.0)
                .feedbackResponseRate(12.5) // Indicative baseline
                .troubleshootingSessionsStarted(tsSessions)
                .troubleshootingConfirmedResolutions(tsResolved)
                .troubleshootingEscalations(tsEscalated)
                .troubleshootingDeflectionRate(Math.round(tsDeflection * 10.0) / 10.0)
                .topPerformingArticles(top)
                .attentionRequiredArticles(attention)
                .build();
    }

    // =========================================================================
    // HELPER & MAPPING METHODS
    // =========================================================================

    private void trackNegativeFeedbackSignal(SupportKnowledgeArticleEntity article, String category, String comment) {
        String key = "FEEDBACK:" + article.getArticleId() + ":" + category;
        CreateContentGapRequest gapReq = CreateContentGapRequest.builder()
                .gapCategory("NEGATIVE_FEEDBACK_CLUSTER")
                .topicTitle("Negative Feedback: " + article.getTitle())
                .relatedArticleId(article.getArticleId())
                .issueType(article.getPrimaryCategory())
                .evidenceSummary("Reader reported: " + (comment != null ? comment : category))
                .priority("HIGH")
                .build();
        createOrIncrementContentGap(gapReq, null);
    }

    private String generateGapGroupingKey(CreateContentGapRequest req) {
        if (req.getRelatedArticleId() != null && !req.getRelatedArticleId().isBlank()) {
            return "GAP:ART:" + req.getRelatedArticleId().trim() + ":" + req.getGapCategory();
        }
        if (req.getRelatedFlowId() != null && !req.getRelatedFlowId().isBlank()) {
            return "GAP:FLOW:" + req.getRelatedFlowId().trim() + ":" + req.getGapCategory();
        }
        String ctx = req.getContextId() != null ? req.getContextId().trim() : "GLOBAL";
        String topic = req.getTopicTitle().trim().toLowerCase().replaceAll("[^a-z0-9]", "_");
        return "GAP:CTX:" + ctx + ":" + topic;
    }

    private int calculateChecklistScore(List<AuditChecklistItemDto> checklist) {
        if (checklist == null || checklist.isEmpty()) return 0;
        long passedCount = checklist.stream().filter(AuditChecklistItemDto::isPassed).count();
        return (int) Math.round((passedCount * 100.0) / checklist.size());
    }

    private List<AuditChecklistItemDto> getDefaultChecklist() {
        return List.of(
                AuditChecklistItemDto.builder().checkId("CHK-01").itemText("Instructions accurately describe supported behavior").passed(true).build(),
                AuditChecklistItemDto.builder().checkId("CHK-02").itemText("Required prerequisite steps are clearly stated").passed(true).build(),
                AuditChecklistItemDto.builder().checkId("CHK-03").itemText("Links and external references are valid and active").passed(true).build(),
                AuditChecklistItemDto.builder().checkId("CHK-04").itemText("Terminology matches platform standards and user role").passed(true).build(),
                AuditChecklistItemDto.builder().checkId("CHK-05").itemText("Security or sensitive procedures are not improperly exposed").passed(true).build()
        );
    }

    private String serializeChecklist(List<AuditChecklistItemDto> checklist) {
        try {
            return objectMapper.writeValueAsString(checklist);
        } catch (Exception e) {
            log.error("Failed to serialize audit checklist", e);
            return "[]";
        }
    }

    private List<AuditChecklistItemDto> deserializeChecklist(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new TypeReference<List<AuditChecklistItemDto>>() {});
        } catch (Exception e) {
            log.error("Failed to deserialize audit checklist", e);
            return new ArrayList<>();
        }
    }

    private ArticleFeedbackDto mapFeedbackToDto(SupportKnowledgeArticleFeedbackEntity f, String articleTitle) {
        return ArticleFeedbackDto.builder()
                .feedbackId(f.getFeedbackId())
                .articleId(f.getArticleId())
                .articleTitle(articleTitle)
                .revisionNumber(f.getRevisionNumber())
                .userId(f.getUserId())
                .userEmail(f.getUserEmail())
                .userRole(f.getUserRole())
                .companyId(f.getCompanyId())
                .isHelpful(f.isHelpful())
                .feedbackCategory(f.getFeedbackCategory())
                .commentText(f.getCommentText())
                .reviewStatus(f.getReviewStatus())
                .reviewedBy(f.getReviewedBy())
                .reviewedAt(f.getReviewedAt())
                .moderationNotes(f.getModerationNotes())
                .createdAt(f.getCreatedAt())
                .build();
    }

    private QualityAuditDto mapAuditToDto(SupportKnowledgeQualityAuditEntity a) {
        List<AuditChecklistItemDto> checklist = deserializeChecklist(a.getChecklistJson());
        int findingsCount = (int) findingRepository.findByAuditId(a.getAuditId()).size();

        return QualityAuditDto.builder()
                .auditId(a.getAuditId())
                .articleId(a.getArticleId())
                .revisionNumber(a.getRevisionNumber())
                .auditType(a.getAuditType())
                .auditorId(a.getAuditorId())
                .auditorName(a.getAuditorName())
                .auditStatus(a.getAuditStatus())
                .checklist(checklist)
                .totalScore(a.getTotalScore())
                .conclusionNotes(a.getConclusionNotes())
                .findingsCount(findingsCount)
                .createdAt(a.getCreatedAt())
                .startedAt(a.getStartedAt())
                .completedAt(a.getCompletedAt())
                .build();
    }

    private QualityFindingDto mapFindingToDto(SupportKnowledgeQualityFindingEntity f) {
        return QualityFindingDto.builder()
                .findingId(f.getFindingId())
                .auditId(f.getAuditId())
                .articleId(f.getArticleId())
                .revisionNumber(f.getRevisionNumber())
                .findingCategory(f.getFindingCategory())
                .severity(f.getSeverity())
                .description(f.getDescription())
                .evidenceReference(f.getEvidenceReference())
                .recommendedAction(f.getRecommendedAction())
                .status(f.getStatus())
                .createdAt(f.getCreatedAt())
                .resolvedAt(f.getResolvedAt())
                .build();
    }

    private ReviewScheduleDto mapReviewScheduleToDto(SupportKnowledgeReviewScheduleEntity s) {
        boolean overdue = s.getNextReviewDueAt().isBefore(LocalDateTime.now());
        return ReviewScheduleDto.builder()
                .scheduleId(s.getScheduleId())
                .articleId(s.getArticleId())
                .reviewIntervalDays(s.getReviewIntervalDays())
                .lastReviewedAt(s.getLastReviewedAt())
                .lastAuditId(s.getLastAuditId())
                .nextReviewDueAt(s.getNextReviewDueAt())
                .responsibleTeam(s.getResponsibleTeam())
                .reviewStatus(overdue ? "OVERDUE" : s.getReviewStatus())
                .isOverdue(overdue)
                .build();
    }

    private ContentGapDto mapGapToDto(SupportKnowledgeContentGapEntity g) {
        return ContentGapDto.builder()
                .gapId(g.getGapId())
                .groupingKey(g.getGroupingKey())
                .gapCategory(g.getGapCategory())
                .topicTitle(g.getTopicTitle())
                .contextId(g.getContextId())
                .issueType(g.getIssueType())
                .relatedArticleId(g.getRelatedArticleId())
                .relatedFlowId(g.getRelatedFlowId())
                .evidenceSummary(g.getEvidenceSummary())
                .occurrenceCount(g.getOccurrenceCount())
                .priority(g.getPriority())
                .status(g.getStatus())
                .assignedOwner(g.getAssignedOwner())
                .firstObservedAt(g.getFirstObservedAt())
                .lastObservedAt(g.getLastObservedAt())
                .resolvedAt(g.getResolvedAt())
                .build();
    }

    private CorrectiveActionDto mapActionToDto(SupportKnowledgeCorrectiveActionEntity a) {
        return CorrectiveActionDto.builder()
                .actionId(a.getActionId())
                .title(a.getTitle())
                .description(a.getDescription())
                .sourceType(a.getSourceType())
                .sourceId(a.getSourceId())
                .articleId(a.getArticleId())
                .assignedOwner(a.getAssignedOwner())
                .priority(a.getPriority())
                .dueDate(a.getDueDate())
                .status(a.getStatus())
                .resolutionNotes(a.getResolutionNotes())
                .verifiedBy(a.getVerifiedBy())
                .verifiedAt(a.getVerifiedAt())
                .createdAt(a.getCreatedAt())
                .completedAt(a.getCompletedAt())
                .build();
    }
}

