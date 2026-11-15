package com.hyrrapp.modules.support.knowledge.quality;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.quality.dto.*;
import com.hyrrapp.modules.support.knowledge.quality.entity.*;
import com.hyrrapp.modules.support.knowledge.quality.repository.*;
import com.hyrrapp.modules.support.knowledge.quality.service.impl.KnowledgeQualityServiceImpl;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KnowledgeQualityServiceTest {

    @Mock
    private SupportKnowledgeArticleFeedbackRepository feedbackRepository;

    @Mock
    private SupportKnowledgeQualityAuditRepository auditRepository;

    @Mock
    private SupportKnowledgeQualityFindingRepository findingRepository;

    @Mock
    private SupportKnowledgeReviewScheduleRepository reviewScheduleRepository;

    @Mock
    private SupportKnowledgeContentGapRepository contentGapRepository;

    @Mock
    private SupportKnowledgeCorrectiveActionRepository correctiveActionRepository;

    @Mock
    private SupportKnowledgeArticleRepository articleRepository;

    @Mock
    private SupportTroubleshootingSessionRepository troubleshootingSessionRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @InjectMocks
    private KnowledgeQualityServiceImpl qualityService;

    private UserPrincipal testUser;
    private UserPrincipal auditorUser;
    private SupportKnowledgeArticleEntity testArticle;

    @BeforeEach
    void setUp() {
        testUser = UserPrincipal.builder()
                .id(100L)
                .email("user@example.com")
                .firstName("Regular")
                .lastName("User")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        auditorUser = UserPrincipal.builder()
                .id(200L)
                .email("auditor@example.com")
                .firstName("Quality")
                .lastName("Auditor")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_QUALITY_AUDITOR")))
                .build();

        testArticle = SupportKnowledgeArticleEntity.builder()
                .id(1L)
                .articleId("ART-AUTH-RESET-01")
                .slug("password-reset-guide")
                .title("Password Reset Guide")
                .summary("Step-by-step instructions for resetting credentials")
                .content("<p>Go to login page and click Forgot Password</p>")
                .articleType("TROUBLESHOOTING")
                .visibilityScope("PUBLIC")
                .lifecycleState("PUBLISHED")
                .primaryCategory("AUTHENTICATION")
                .viewCount(150)
                .build();
    }

    @Test
    @DisplayName("submitFeedback - Anonymous submission creates new feedback record")
    void testSubmitFeedback_Anonymous_Success() {
        when(articleRepository.findByArticleId("ART-AUTH-RESET-01")).thenReturn(Optional.of(testArticle));
        when(feedbackRepository.save(any(SupportKnowledgeArticleFeedbackEntity.class))).thenAnswer(inv -> {
            SupportKnowledgeArticleFeedbackEntity entity = inv.getArgument(0);
            entity.setId(10L);
            return entity;
        });

        SubmitArticleFeedbackRequest req = SubmitArticleFeedbackRequest.builder()
                .helpful(true)
                .category("HELPFUL")
                .comment("Very clear instructions.")
                .build();

        ArticleFeedbackDto result = qualityService.submitFeedback("ART-AUTH-RESET-01", req, null, "192.168.1.1");

        assertNotNull(result);
        assertEquals("ART-AUTH-RESET-01", result.getArticleId());
        assertTrue(result.isHelpful());
        assertEquals("HELPFUL", result.getFeedbackCategory());
        verify(feedbackRepository).save(any(SupportKnowledgeArticleFeedbackEntity.class));
    }

    @Test
    @DisplayName("submitFeedback - Authenticated user idempotency updates existing record")
    void testSubmitFeedback_Authenticated_IdempotentUpsert() {
        when(articleRepository.findByArticleId("ART-AUTH-RESET-01")).thenReturn(Optional.of(testArticle));

        SupportKnowledgeArticleFeedbackEntity existing = SupportKnowledgeArticleFeedbackEntity.builder()
                .id(5L)
                .feedbackId("FB-OLD-123")
                .articleId("ART-AUTH-RESET-01")
                .userId(100L)
                .isHelpful(true)
                .feedbackCategory("HELPFUL")
                .commentText("Initial vote")
                .reviewStatus("RESOLVED")
                .build();

        when(feedbackRepository.findByArticleIdAndUserId("ART-AUTH-RESET-01", 100L)).thenReturn(Optional.of(existing));
        when(feedbackRepository.save(any(SupportKnowledgeArticleFeedbackEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SubmitArticleFeedbackRequest req = SubmitArticleFeedbackRequest.builder()
                .helpful(false)
                .category("OUTDATED_INFORMATION")
                .comment("Screenshots are now out of date.")
                .build();

        when(contentGapRepository.findByGroupingKey(anyString())).thenReturn(Optional.empty());
        when(contentGapRepository.save(any(SupportKnowledgeContentGapEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ArticleFeedbackDto result = qualityService.submitFeedback("ART-AUTH-RESET-01", req, testUser, "10.0.0.1");

        assertNotNull(result);
        assertEquals("FB-OLD-123", result.getFeedbackId());
        assertFalse(result.isHelpful());
        assertEquals("OUTDATED_INFORMATION", result.getFeedbackCategory());
        verify(contentGapRepository).save(any(SupportKnowledgeContentGapEntity.class));
    }

    @Test
    @DisplayName("moderateFeedback - Moderation with finding creation generates quality finding")
    void testModerateFeedback_WithFindingCreation() {
        SupportKnowledgeArticleFeedbackEntity feedback = SupportKnowledgeArticleFeedbackEntity.builder()
                .id(1L)
                .feedbackId("FB-123")
                .articleId("ART-AUTH-RESET-01")
                .revisionNumber(2)
                .isHelpful(false)
                .feedbackCategory("BROKEN_INSTRUCTIONS_OR_LINKS")
                .commentText("404 on reset link")
                .reviewStatus("NEW")
                .build();

        when(feedbackRepository.findByFeedbackId("FB-123")).thenReturn(Optional.of(feedback));
        when(feedbackRepository.save(any(SupportKnowledgeArticleFeedbackEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(findingRepository.save(any(SupportKnowledgeQualityFindingEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ModerateFeedbackRequest req = ModerateFeedbackRequest.builder()
                .reviewStatus("ACTION_REQUIRED")
                .moderationNotes("Verified link is broken")
                .createFinding(true)
                .findingSeverity("HIGH")
                .recommendedAction("Update link destination")
                .build();

        ArticleFeedbackDto dto = qualityService.moderateFeedback("FB-123", req, "Quality Manager");

        assertNotNull(dto);
        assertEquals("ACTION_REQUIRED", dto.getReviewStatus());
        verify(findingRepository).save(argThat(f ->
                "HIGH".equals(f.getSeverity()) &&
                "BROKEN_INSTRUCTIONS_OR_LINKS".equals(f.getFindingCategory()) &&
                "OPEN".equals(f.getStatus())
        ));
    }

    @Test
    @DisplayName("createAudit - Draft audit creation calculates checklist score without completing")
    void testCreateAudit_Draft() {
        when(articleRepository.findByArticleId("ART-AUTH-RESET-01")).thenReturn(Optional.of(testArticle));
        when(auditRepository.save(any(SupportKnowledgeQualityAuditEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        List<AuditChecklistItemDto> checklist = List.of(
                AuditChecklistItemDto.builder().checkId("CHK-01").itemText("Accuracy").passed(true).build(),
                AuditChecklistItemDto.builder().checkId("CHK-02").itemText("Prerequisites").passed(false).build()
        );

        CreateQualityAuditRequest req = CreateQualityAuditRequest.builder()
                .articleId("ART-AUTH-RESET-01")
                .auditType("PERIODIC_REVIEW")
                .checklist(checklist)
                .conclusionNotes("Draft audit in progress")
                .submitImmediately(false)
                .build();

        QualityAuditDto dto = qualityService.createAudit(req, auditorUser);

        assertNotNull(dto);
        assertEquals("DRAFT", dto.getAuditStatus());
        assertEquals(50, dto.getTotalScore()); // 1 out of 2 = 50%
        verify(reviewScheduleRepository, never()).save(any());
    }

    @Test
    @DisplayName("createAudit - Immediate submission synchronizes review schedule")
    void testCreateAudit_SubmitImmediately_SynchronizesSchedule() {
        when(articleRepository.findByArticleId("ART-AUTH-RESET-01")).thenReturn(Optional.of(testArticle));
        when(auditRepository.save(any(SupportKnowledgeQualityAuditEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SupportKnowledgeReviewScheduleEntity schedule = SupportKnowledgeReviewScheduleEntity.builder()
                .id(1L)
                .scheduleId("SCHED-01")
                .articleId("ART-AUTH-RESET-01")
                .reviewIntervalDays(90)
                .reviewStatus("OVERDUE")
                .build();

        when(reviewScheduleRepository.findByArticleId("ART-AUTH-RESET-01")).thenReturn(Optional.of(schedule));
        when(reviewScheduleRepository.save(any(SupportKnowledgeReviewScheduleEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateQualityAuditRequest req = CreateQualityAuditRequest.builder()
                .articleId("ART-AUTH-RESET-01")
                .auditType("PERIODIC_REVIEW")
                .conclusionNotes("Audit passed all criteria")
                .submitImmediately(true)
                .build();

        QualityAuditDto dto = qualityService.createAudit(req, auditorUser);

        assertNotNull(dto);
        assertEquals("COMPLETED", dto.getAuditStatus());
        verify(reviewScheduleRepository).save(argThat(s ->
                "CURRENT".equals(s.getReviewStatus()) &&
                s.getLastReviewedAt() != null &&
                s.getNextReviewDueAt() != null
        ));
    }

    @Test
    @DisplayName("updateAudit - Completed audit mutation is strictly blocked")
    void testUpdateAudit_CompletedAuditMutationBlocked_ThrowsBadRequest() {
        SupportKnowledgeQualityAuditEntity completed = SupportKnowledgeQualityAuditEntity.builder()
                .auditId("AUD-COMPLETED")
                .articleId("ART-AUTH-RESET-01")
                .auditStatus("COMPLETED")
                .totalScore(90)
                .build();

        when(auditRepository.findByAuditId("AUD-COMPLETED")).thenReturn(Optional.of(completed));

        UpdateQualityAuditRequest req = UpdateQualityAuditRequest.builder()
                .conclusionNotes("Attempt to modify")
                .build();

        assertThrows(BadRequestException.class, () ->
                qualityService.updateAudit("AUD-COMPLETED", req, auditorUser)
        );
    }

    @Test
    @DisplayName("createFinding - Quality finding created with severity verification")
    void testCreateFinding_Success() {
        when(findingRepository.save(any(SupportKnowledgeQualityFindingEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateQualityFindingRequest req = CreateQualityFindingRequest.builder()
                .articleId("ART-AUTH-RESET-01")
                .findingCategory("SECURITY_CONCERN")
                .severity("CRITICAL")
                .description("Production password exposed in example")
                .recommendedAction("Obfuscate sensitive values immediately")
                .build();

        QualityFindingDto dto = qualityService.createFinding(req, auditorUser);

        assertNotNull(dto);
        assertEquals("CRITICAL", dto.getSeverity());
        assertEquals("OPEN", dto.getStatus());
        verify(findingRepository).save(any(SupportKnowledgeQualityFindingEntity.class));
    }

    @Test
    @DisplayName("evaluateReviewFreshness - Overdue review schedules are flagged")
    void testEvaluateReviewFreshness_MarksOverdue() {
        SupportKnowledgeReviewScheduleEntity overdue = SupportKnowledgeReviewScheduleEntity.builder()
                .id(1L)
                .scheduleId("SCH-1")
                .articleId("ART-1")
                .nextReviewDueAt(LocalDateTime.now().minusDays(5))
                .reviewStatus("CURRENT")
                .build();

        when(reviewScheduleRepository.findAll()).thenReturn(List.of(overdue));
        when(reviewScheduleRepository.save(any(SupportKnowledgeReviewScheduleEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        qualityService.evaluateReviewFreshness();

        assertEquals("OVERDUE", overdue.getReviewStatus());
        verify(reviewScheduleRepository).save(overdue);
    }

    @Test
    @DisplayName("calculateQualityScore - Deterministic policy v1.0 produces score breakdown")
    void testCalculateQualityScore_DeterministicPolicyV1() {
        when(articleRepository.findByArticleId("ART-AUTH-RESET-01")).thenReturn(Optional.of(testArticle));

        // 1. Audit completed with 80% raw score -> 32/40 checklist points
        SupportKnowledgeQualityAuditEntity audit = SupportKnowledgeQualityAuditEntity.builder()
                .auditId("AUD-1")
                .articleId("ART-AUTH-RESET-01")
                .auditStatus("COMPLETED")
                .totalScore(80)
                .completedAt(LocalDateTime.now().minusDays(10))
                .build();
        when(auditRepository.findTopByArticleIdAndAuditStatusOrderByCompletedAtDesc("ART-AUTH-RESET-01", "COMPLETED"))
                .thenReturn(Optional.of(audit));

        // 2. Feedback: 8 out of 10 helpful -> 80% helpful ratio -> 24/30 helpfulness points
        when(feedbackRepository.countByArticleId("ART-AUTH-RESET-01")).thenReturn(10L);
        when(feedbackRepository.countByArticleIdAndIsHelpfulTrue("ART-AUTH-RESET-01")).thenReturn(8L);

        // 3. Review schedule: Current, due in 60 days -> 20/20 freshness points
        SupportKnowledgeReviewScheduleEntity schedule = SupportKnowledgeReviewScheduleEntity.builder()
                .articleId("ART-AUTH-RESET-01")
                .nextReviewDueAt(LocalDateTime.now().plusDays(60))
                .build();
        when(reviewScheduleRepository.findByArticleId("ART-AUTH-RESET-01")).thenReturn(Optional.of(schedule));

        // 4. Open findings: 1 MEDIUM finding -> -5 points penalty
        SupportKnowledgeQualityFindingEntity finding = SupportKnowledgeQualityFindingEntity.builder()
                .articleId("ART-AUTH-RESET-01")
                .severity("MEDIUM")
                .status("OPEN")
                .build();
        when(findingRepository.findByArticleIdAndStatus("ART-AUTH-RESET-01", "OPEN"))
                .thenReturn(List.of(finding));

        // Expected overall score: 32 + 24 + 20 - 5 = 71 points -> GOOD
        QualityScoreDto score = qualityService.calculateQualityScore("ART-AUTH-RESET-01");

        assertNotNull(score);
        assertEquals(71, score.getOverallScore());
        assertEquals(32, score.getChecklistScore());
        assertEquals(24, score.getHelpfulnessScore());
        assertEquals(20, score.getFreshnessScore());
        assertEquals(5, score.getFindingPenalty());
        assertEquals("GOOD", score.getQualityStatus());
        assertEquals("v1.0", score.getPolicyVersion());
        assertFalse(score.isHasInsufficientEvidence());
    }

    @Test
    @DisplayName("calculateQualityScore - Insufficient evidence sets honest disclaimer")
    void testCalculateQualityScore_InsufficientEvidence() {
        when(articleRepository.findByArticleId("ART-AUTH-RESET-01")).thenReturn(Optional.of(testArticle));
        when(auditRepository.findTopByArticleIdAndAuditStatusOrderByCompletedAtDesc("ART-AUTH-RESET-01", "COMPLETED"))
                .thenReturn(Optional.empty());
        when(feedbackRepository.countByArticleId("ART-AUTH-RESET-01")).thenReturn(0L);
        when(reviewScheduleRepository.findByArticleId("ART-AUTH-RESET-01")).thenReturn(Optional.empty());
        when(findingRepository.findByArticleIdAndStatus("ART-AUTH-RESET-01", "OPEN")).thenReturn(Collections.emptyList());

        QualityScoreDto score = qualityService.calculateQualityScore("ART-AUTH-RESET-01");

        assertNotNull(score);
        assertEquals("INSUFFICIENT_EVIDENCE", score.getQualityStatus());
        assertTrue(score.isHasInsufficientEvidence());
        assertNotNull(score.getLimitationsDisclaimer());
        assertTrue(score.getLimitationsDisclaimer().contains("Insufficient evidence"));
    }

    @Test
    @DisplayName("createOrIncrementContentGap - Deduplicates and increments occurrence count")
    void testCreateOrIncrementContentGap_IncrementsOccurrence() {
        SupportKnowledgeContentGapEntity existing = SupportKnowledgeContentGapEntity.builder()
                .gapId("GAP-123")
                .groupingKey("MISSING_TOPIC:FIDO2")
                .topicTitle("FIDO2 Hardware Keys")
                .occurrenceCount(2)
                .status("OPEN")
                .build();

        when(contentGapRepository.findByGroupingKey(anyString())).thenReturn(Optional.of(existing));
        when(contentGapRepository.save(any(SupportKnowledgeContentGapEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateContentGapRequest req = CreateContentGapRequest.builder()
                .gapCategory("MISSING_TOPIC")
                .topicTitle("FIDO2 Hardware Keys")
                .evidenceSummary("Multiple customer requests")
                .build();

        ContentGapDto dto = qualityService.createOrIncrementContentGap(req, testUser);

        assertNotNull(dto);
        assertEquals(3, dto.getOccurrenceCount());
        verify(contentGapRepository).save(argThat(g -> g.getOccurrenceCount() == 3));
    }

    @Test
    @DisplayName("correctiveAction - Complete and verify lifecycle transitions")
    void testCorrectiveAction_Lifecycle() {
        SupportKnowledgeCorrectiveActionEntity action = SupportKnowledgeCorrectiveActionEntity.builder()
                .actionId("ACT-1")
                .title("Update screenshot")
                .status("OPEN")
                .build();

        when(correctiveActionRepository.findByActionId("ACT-1")).thenReturn(Optional.of(action));
        when(correctiveActionRepository.save(any(SupportKnowledgeCorrectiveActionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. Progress to COMPLETED
        UpdateCorrectiveActionRequest completeReq = UpdateCorrectiveActionRequest.builder()
                .status("COMPLETED")
                .resolutionNotes("New screenshot captured and uploaded")
                .build();

        CorrectiveActionDto completedDto = qualityService.updateCorrectiveAction("ACT-1", completeReq, testUser);
        assertEquals("COMPLETED", completedDto.getStatus());
        assertNull(completedDto.getVerifiedBy());

        // 2. Verify by Auditor
        UpdateCorrectiveActionRequest verifyReq = UpdateCorrectiveActionRequest.builder()
                .status("VERIFIED")
                .verified(true)
                .build();

        CorrectiveActionDto verifiedDto = qualityService.updateCorrectiveAction("ACT-1", verifyReq, auditorUser);
        assertEquals("VERIFIED", verifiedDto.getStatus());
        assertEquals("Quality Auditor", verifiedDto.getVerifiedBy());
        assertNotNull(verifiedDto.getVerifiedAt());
    }
}
