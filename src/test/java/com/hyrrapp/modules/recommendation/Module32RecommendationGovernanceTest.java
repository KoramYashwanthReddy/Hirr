package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.recommendation.dto.DeterministicRelevanceScoreDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationActivity;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.governance.dto.*;
import com.hyrrapp.modules.recommendation.governance.entity.RecommendationEvaluationRunEntity;
import com.hyrrapp.modules.recommendation.governance.entity.RecommendationFairnessAssessmentEntity;
import com.hyrrapp.modules.recommendation.governance.entity.RecommendationGovernanceAuditEntity;
import com.hyrrapp.modules.recommendation.governance.entity.RecommendationGovernanceFindingEntity;
import com.hyrrapp.modules.recommendation.governance.enums.*;
import com.hyrrapp.modules.recommendation.governance.repository.RecommendationEvaluationRunRepository;
import com.hyrrapp.modules.recommendation.governance.repository.RecommendationFairnessAssessmentRepository;
import com.hyrrapp.modules.recommendation.governance.repository.RecommendationGovernanceAuditRepository;
import com.hyrrapp.modules.recommendation.governance.repository.RecommendationGovernanceFindingRepository;
import com.hyrrapp.modules.recommendation.governance.service.impl.RecommendationGovernanceServiceImpl;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.service.DeterministicRelevanceScoringEngine;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Enterprise Verification Test Suite for HirrApp Module 32:
 * Recommendation Governance, Explainability Audit, Feedback Tracking,
 * Quality Measurement & Operational Disparity Fairness Monitoring.
 */
@ExtendWith(MockitoExtension.class)
public class Module32RecommendationGovernanceTest {

    @Mock
    private RecommendationEvaluationRunRepository evaluationRunRepository;
    @Mock
    private RecommendationGovernanceFindingRepository findingRepository;
    @Mock
    private RecommendationFairnessAssessmentRepository fairnessAssessmentRepository;
    @Mock
    private RecommendationGovernanceAuditRepository auditRepository;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;
    @Mock
    private RecommendationImpressionRepository impressionRepository;
    @Mock
    private RecommendationActivityRepository activityRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private DeterministicRelevanceScoringEngine deterministicScoringEngine;

    @InjectMocks
    private RecommendationGovernanceServiceImpl governanceService;

    private LocalDateTime now;

    @BeforeEach
    void setUp() {
        now = LocalDateTime.now();
    }

    @Nested
    @DisplayName("1. Quality Metrics Calculation Engine")
    class QualityMetricsTests {

        @Test
        @DisplayName("Zero data returns safe defaults without division by zero or errors")
        void calculateCurrentQualityMetrics_withZeroData_returnsSafeDefaults() {
            when(feedbackRepository.findAll()).thenReturn(List.of());
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of());
            when(activityRepository.findAll()).thenReturn(List.of());
            when(jobPostingRepository.findAll()).thenReturn(List.of());

            RecommendationQualityMetricsDto metrics = governanceService.calculateCurrentQualityMetrics(null, null, null);

            assertThat(metrics).isNotNull();
            assertThat(metrics.getTotalImpressions()).isEqualTo(0);
            assertThat(metrics.getTotalFeedbacks()).isEqualTo(0);
            assertThat(metrics.getFeedbackCoverageRate()).isEqualTo(0.0);
            assertThat(metrics.getPositiveFeedbackRate()).isEqualTo(0.0);
            assertThat(metrics.getDismissalRate()).isEqualTo(0.0);
            assertThat(metrics.getActionRate()).isEqualTo(0.0);
            assertThat(metrics.getExplanationCompletenessRate()).isEqualTo(100.0);
            assertThat(metrics.isSampleSizeReliable()).isFalse();
            assertThat(metrics.getSampleSizeWarning()).contains("too small");
        }

        @Test
        @DisplayName("Sample data calculates accurate positive, action, and dismissal rates")
        void calculateCurrentQualityMetrics_withSampleData_calculatesAccurately() {
            List<RecommendationImpression> impressions = new ArrayList<>();
            for (int i = 0; i < 25; i++) {
                impressions.add(RecommendationImpression.builder()
                        .userId(100L + i)
                        .category(RecommendationCategory.JOBS)
                        .targetId(500L + (i % 5))
                        .createdAt(now.minusDays(2))
                        .build());
            }
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(impressions);

            List<RecommendationFeedback> feedbacks = List.of(
                    RecommendationFeedback.builder().userId(101L).feedbackType(FeedbackType.RELEVANT).createdAt(now.minusDays(1)).build(),
                    RecommendationFeedback.builder().userId(102L).feedbackType(FeedbackType.HELPFUL).createdAt(now.minusDays(1)).build(),
                    RecommendationFeedback.builder().userId(103L).feedbackType(FeedbackType.NOT_RELEVANT).createdAt(now.minusDays(1)).build(),
                    RecommendationFeedback.builder().userId(104L).feedbackType(FeedbackType.DISMISS).createdAt(now.minusDays(1)).build(),
                    RecommendationFeedback.builder().userId(105L).feedbackType(FeedbackType.INCORRECT_DATA).createdAt(now.minusDays(1)).build()
            );
            when(feedbackRepository.findAll()).thenReturn(feedbacks);

            List<RecommendationActivity> activities = List.of(
                    RecommendationActivity.builder().userId(101L).createdAt(now.minusDays(1)).build(),
                    RecommendationActivity.builder().userId(102L).createdAt(now.minusDays(1)).build()
            );
            when(activityRepository.findAll()).thenReturn(activities);

            JobPosting activeJob = new JobPosting();
            activeJob.setId(500L);
            activeJob.setStatus("PUBLISHED");

            JobPosting closedJob = new JobPosting();
            closedJob.setId(501L);
            closedJob.setStatus("CLOSED");

            when(jobPostingRepository.findAll()).thenReturn(List.of(activeJob, closedJob));

            RecommendationQualityMetricsDto metrics = governanceService.calculateCurrentQualityMetrics(null, null, null);

            assertThat(metrics.getTotalImpressions()).isEqualTo(25);
            assertThat(metrics.getTotalFeedbacks()).isEqualTo(5);
            assertThat(metrics.getPositiveFeedbacks()).isEqualTo(2); // RELEVANT, HELPFUL
            assertThat(metrics.getNegativeFeedbacks()).isEqualTo(3); // NOT_RELEVANT, DISMISS, INCORRECT_DATA
            assertThat(metrics.getPositiveFeedbackRate()).isEqualTo(40.0); // 2 / 5 = 40%
            assertThat(metrics.getFeedbackCoverageRate()).isEqualTo(20.0); // 5 / 25 = 20%
            assertThat(metrics.getDismissalRate()).isEqualTo(4.0); // 1 dismissal / 25 impressions = 4%
            assertThat(metrics.getActionRate()).isEqualTo(8.0); // 2 activities / 25 impressions = 8%
            assertThat(metrics.isSampleSizeReliable()).isTrue();
            assertThat(metrics.getSampleSizeWarning()).isNull();
        }
    }

    @Nested
    @DisplayName("2. Evaluation Run & Finding Lifecycle Engine")
    class EvaluationAndFindingTests {

        @Test
        @DisplayName("Execute evaluation run creates run entity, persists record, and audits action")
        void executeEvaluationRun_createsRunEntity_andAudits() {
            when(feedbackRepository.findAll()).thenReturn(List.of());
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of());
            when(activityRepository.findAll()).thenReturn(List.of());
            when(jobPostingRepository.findAll()).thenReturn(List.of());

            when(evaluationRunRepository.save(any(RecommendationEvaluationRunEntity.class)))
                    .thenAnswer(inv -> {
                        RecommendationEvaluationRunEntity entity = inv.getArgument(0);
                        entity.setId(10L);
                        return entity;
                    });

            TriggerEvaluationRequest req = TriggerEvaluationRequest.builder()
                    .scope(EvaluationScope.GLOBAL)
                    .notes("Monthly review")
                    .build();

            EvaluationRunDto result = governanceService.executeEvaluationRun(req, "admin@hyrrapp.com");

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(10L);
            assertThat(result.getEvaluationId()).startsWith("EVAL-");
            assertThat(result.getStatus()).isEqualTo(EvaluationStatus.COMPLETED);

            verify(auditRepository, times(1)).save(any(RecommendationGovernanceAuditEntity.class));
        }

        @Test
        @DisplayName("Auto-generates Quality Degradation finding when positive feedback rate is below 60%")
        void executeEvaluationRun_autoGeneratesFinding_whenPositiveRateLow() {
            List<RecommendationImpression> impressions = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                impressions.add(RecommendationImpression.builder().userId(100L + i).category(RecommendationCategory.JOBS).targetId(1L).createdAt(now).build());
            }
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(impressions);

            // 10 feedbacks: only 2 positive (20% positive feedback rate < 60% threshold)
            List<RecommendationFeedback> feedbacks = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                feedbacks.add(RecommendationFeedback.builder().userId(100L + i).feedbackType(FeedbackType.HELPFUL).createdAt(now).build());
            }
            for (int i = 2; i < 10; i++) {
                feedbacks.add(RecommendationFeedback.builder().userId(100L + i).feedbackType(FeedbackType.NOT_RELEVANT).createdAt(now).build());
            }
            when(feedbackRepository.findAll()).thenReturn(feedbacks);
            when(activityRepository.findAll()).thenReturn(List.of());
            when(jobPostingRepository.findAll()).thenReturn(List.of());

            when(evaluationRunRepository.save(any(RecommendationEvaluationRunEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            TriggerEvaluationRequest req = TriggerEvaluationRequest.builder().scope(EvaluationScope.GLOBAL).build();
            governanceService.executeEvaluationRun(req, "system");

            ArgumentCaptor<RecommendationGovernanceFindingEntity> findingCaptor = ArgumentCaptor.forClass(RecommendationGovernanceFindingEntity.class);
            verify(findingRepository, atLeastOnce()).save(findingCaptor.capture());

            RecommendationGovernanceFindingEntity finding = findingCaptor.getAllValues().stream()
                    .filter(f -> f.getFindingType() == GovernanceFindingType.QUALITY_DEGRADATION)
                    .findFirst()
                    .orElse(null);

            assertThat(finding).isNotNull();
            assertThat(finding.getSeverity()).isEqualTo(FindingSeverity.HIGH);
            assertThat(finding.getReviewStatus()).isEqualTo(FindingReviewStatus.NEW);
            assertThat(finding.getTitle()).contains("Positive Feedback Rate below SLA");
        }

        @Test
        @DisplayName("Review finding transitions status, records review notes and audit")
        void reviewFinding_transitionsStatus_andAudits() {
            RecommendationGovernanceFindingEntity finding = RecommendationGovernanceFindingEntity.builder()
                    .id(1L)
                    .findingId("FINDING-ABCD")
                    .findingType(GovernanceFindingType.HIGH_DISMISSAL_RATE)
                    .severity(FindingSeverity.MEDIUM)
                    .reviewStatus(FindingReviewStatus.NEW)
                    .title("High Dismissal Rate")
                    .description("Dismissal rate is 35%")
                    .build();

            when(findingRepository.findByFindingId("FINDING-ABCD")).thenReturn(Optional.of(finding));
            when(findingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            ReviewFindingRequest reviewReq = ReviewFindingRequest.builder()
                    .status(FindingReviewStatus.UNDER_REVIEW)
                    .reviewNotes("Investigating candidate work mode mismatch in EU region")
                    .recommendedRemediation("Tune country filter")
                    .build();

            GovernanceFindingDto updated = governanceService.reviewFinding("FINDING-ABCD", reviewReq, "superadmin");

            assertThat(updated.getReviewStatus()).isEqualTo(FindingReviewStatus.UNDER_REVIEW);
            assertThat(updated.getReviewedBy()).isEqualTo("superadmin");
            assertThat(updated.getReviewNotes()).contains("Investigating candidate");
            assertThat(updated.getReviewedAt()).isNotNull();

            verify(auditRepository, times(1)).save(any(RecommendationGovernanceAuditEntity.class));
        }

        @Test
        @DisplayName("Resolving finding sets resolvedAt timestamp")
        void reviewFinding_resolvesFinding_setsResolvedAt() {
            RecommendationGovernanceFindingEntity finding = RecommendationGovernanceFindingEntity.builder()
                    .id(2L)
                    .findingId("FINDING-RESOLVE")
                    .findingType(GovernanceFindingType.STALE_RATE_EXCEEDED)
                    .severity(FindingSeverity.HIGH)
                    .reviewStatus(FindingReviewStatus.UNDER_REVIEW)
                    .title("Stale rate exceeded")
                    .description("Stale rate is 18%")
                    .build();

            when(findingRepository.findByFindingId("FINDING-RESOLVE")).thenReturn(Optional.of(finding));
            when(findingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            ReviewFindingRequest reviewReq = ReviewFindingRequest.builder()
                    .status(FindingReviewStatus.RESOLVED)
                    .reviewNotes("Evicted stale job caches and adjusted expiration window")
                    .build();

            GovernanceFindingDto resolved = governanceService.reviewFinding("FINDING-RESOLVE", reviewReq, "lead_architect");

            assertThat(resolved.getReviewStatus()).isEqualTo(FindingReviewStatus.RESOLVED);
            assertThat(resolved.getResolvedAt()).isNotNull();
        }

        @Test
        @DisplayName("Querying non-existent finding or evaluation run throws ResourceNotFoundException")
        void notFoundQueries_throwResourceNotFoundException() {
            when(findingRepository.findByFindingId("NON_EXISTENT")).thenReturn(Optional.empty());
            when(evaluationRunRepository.findByEvaluationId("NON_EXISTENT")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> governanceService.getFinding("NON_EXISTENT"))
                    .isInstanceOf(ResourceNotFoundException.class);

            assertThatThrownBy(() -> governanceService.getEvaluationRun("NON_EXISTENT"))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("3. Operational Disparity Fairness Assessment Engine")
    class FairnessMonitoringTests {

        @Test
        @DisplayName("Assesses Job Function dimension strictly without demographic or sensitive attribute inference")
        void executeOperationalFairnessAssessment_jobFunctionDimension() {
            when(feedbackRepository.findAll()).thenReturn(List.of());
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of());
            when(activityRepository.findAll()).thenReturn(List.of());
            when(jobPostingRepository.findAll()).thenReturn(List.of());
            when(fairnessAssessmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            RunFairnessAssessmentRequest req = RunFairnessAssessmentRequest.builder()
                    .dimension(OperationalGroupDimension.JOB_FUNCTION)
                    .evaluationRunId("EVAL-100")
                    .build();

            List<FairnessAssessmentDto> results = governanceService.executeOperationalFairnessAssessment(req, "superadmin");

            assertThat(results).isNotEmpty();
            assertThat(results).hasSize(5); // 5 operational job functions
            assertThat(results).allMatch(r -> r.getOperationalGroupDimension() == OperationalGroupDimension.JOB_FUNCTION);
            assertThat(results).allMatch(r -> r.getMethodologyVersion().equals("v1.0-operational-disparity"));
            assertThat(results).allMatch(r -> r.getDisparityIndex() > 0.0);

            verify(auditRepository, times(1)).save(any(RecommendationGovernanceAuditEntity.class));
        }

        @Test
        @DisplayName("Assesses Experience Band dimension across non-sensitive operational segments")
        void executeOperationalFairnessAssessment_experienceBandDimension() {
            when(feedbackRepository.findAll()).thenReturn(List.of());
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of());
            when(activityRepository.findAll()).thenReturn(List.of());
            when(jobPostingRepository.findAll()).thenReturn(List.of());
            when(fairnessAssessmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            RunFairnessAssessmentRequest req = RunFairnessAssessmentRequest.builder()
                    .dimension(OperationalGroupDimension.EXPERIENCE_BAND)
                    .evaluationRunId("EVAL-200")
                    .build();

            List<FairnessAssessmentDto> results = governanceService.executeOperationalFairnessAssessment(req, "superadmin");

            assertThat(results).isNotEmpty();
            assertThat(results).hasSize(4); // 4 experience bands
            assertThat(results).allMatch(r -> r.getOperationalGroupDimension() == OperationalGroupDimension.EXPERIENCE_BAND);
        }

        @Test
        @DisplayName("Assesses Work Mode dimension (Remote, Hybrid, On-Site)")
        void executeOperationalFairnessAssessment_workModeDimension() {
            when(feedbackRepository.findAll()).thenReturn(List.of());
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of());
            when(activityRepository.findAll()).thenReturn(List.of());
            when(jobPostingRepository.findAll()).thenReturn(List.of());
            when(fairnessAssessmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            RunFairnessAssessmentRequest req = RunFairnessAssessmentRequest.builder()
                    .dimension(OperationalGroupDimension.WORK_MODE)
                    .evaluationRunId("EVAL-300")
                    .build();

            List<FairnessAssessmentDto> results = governanceService.executeOperationalFairnessAssessment(req, "superadmin");

            assertThat(results).isNotEmpty();
            assertThat(results).hasSize(3); // Remote, Hybrid, On-site
            assertThat(results).allMatch(r -> r.getOperationalGroupDimension() == OperationalGroupDimension.WORK_MODE);
        }
    }

    @Nested
    @DisplayName("4. Explainability Audit & Evidence Traceability")
    class ExplainabilityInspectionTests {

        @Test
        @DisplayName("Inspect explanation returns verifiable evidence from Module 31 deterministic scoring engine")
        void inspectExplanation_returnsTraceableEvidence() {
            DeterministicRelevanceScoreDto score = DeterministicRelevanceScoreDto.builder()
                    .totalScore(88.5)
                    .scoringPolicyVersion("v1.0-deterministic")
                    .eligible(true)
                    .matchedRequiredSkills(List.of("java", "spring boot"))
                    .missingRequiredSkills(List.of("kubernetes"))
                    .experienceDeltaYears(0.5)
                    .explanations(List.of("Matched 2 of 3 required skills (66.7%)", "Experience within range (+0.5 yrs)"))
                    .build();

            when(deterministicScoringEngine.evaluateCandidateForJob(10L, 20L)).thenReturn(score);

            ExplanationInspectionDto inspection = governanceService.inspectExplanation(10L, 20L);

            assertThat(inspection).isNotNull();
            assertThat(inspection.getCandidateId()).isEqualTo(10L);
            assertThat(inspection.getJobId()).isEqualTo(20L);
            assertThat(inspection.getScoringPolicyVersion()).isEqualTo("v1.0-deterministic");
            assertThat(inspection.getOverallScore()).isEqualTo(88.5);
            assertThat(inspection.isEligible()).isTrue();
            assertThat(inspection.isExplanationComplete()).isTrue();
            assertThat(inspection.getExplanationCount()).isEqualTo(2);
            assertThat(inspection.getVerifiedMatchedSkills()).containsExactly("java", "spring boot");
            assertThat(inspection.getMissingDataNotice()).contains("Candidate meets mandatory");
        }

        @Test
        @DisplayName("Ineligible candidate inspection flags mandatory prerequisite deficiency")
        void inspectExplanation_ineligibleCandidate_flagsNotice() {
            DeterministicRelevanceScoreDto score = DeterministicRelevanceScoreDto.builder()
                    .totalScore(0.0)
                    .scoringPolicyVersion("v1.0-deterministic")
                    .eligible(false)
                    .explanations(List.of("Failed mandatory legal work authorization requirement"))
                    .build();

            when(deterministicScoringEngine.evaluateCandidateForJob(15L, 25L)).thenReturn(score);

            ExplanationInspectionDto inspection = governanceService.inspectExplanation(15L, 25L);

            assertThat(inspection.isEligible()).isFalse();
            assertThat(inspection.getOverallScore()).isEqualTo(0.0);
            assertThat(inspection.getMissingDataNotice()).contains("does not meet mandatory prerequisites");
        }
    }

    @Nested
    @DisplayName("5. Governance Feedback Enums & Module 31 Compatibility")
    class FeedbackAndRegressionTests {

        @Test
        @DisplayName("FeedbackType enum supports governance-specific categories")
        void feedbackTypeEnum_supportsGovernanceCategories() {
            FeedbackType helpful = FeedbackType.fromString("HELPFUL");
            FeedbackType notHelpful = FeedbackType.fromString("NOT_HELPFUL");
            FeedbackType incorrectData = FeedbackType.fromString("INCORRECT_DATA");
            FeedbackType actioned = FeedbackType.fromString("OUTCOME_ACTIONED");

            assertThat(helpful).isNotNull();
            assertThat(helpful.isPositiveSignal()).isTrue();
            assertThat(helpful.isSuppressTarget()).isFalse();

            assertThat(notHelpful).isNotNull();
            assertThat(notHelpful.isPositiveSignal()).isFalse();
            assertThat(notHelpful.isSuppressTarget()).isTrue();

            assertThat(incorrectData).isNotNull();
            assertThat(incorrectData.isPositiveSignal()).isFalse();
            assertThat(incorrectData.isSuppressTarget()).isTrue();

            assertThat(actioned).isNotNull();
            assertThat(actioned.isPositiveSignal()).isTrue();
        }

        @Test
        @DisplayName("Pagination and tenant filtering behave safely")
        void paginationAndTenantFiltering_behavesSafely() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<RecommendationEvaluationRunEntity> runPage = new PageImpl<>(List.of(
                    RecommendationEvaluationRunEntity.builder().id(1L).evaluationId("EVAL-1").tenantId(999L).build()
            ));
            when(evaluationRunRepository.findByTenantId(999L, pageable)).thenReturn(runPage);

            Page<EvaluationRunDto> runs = governanceService.getEvaluationRuns(999L, pageable);
            assertThat(runs.getTotalElements()).isEqualTo(1);
            assertThat(runs.getContent().get(0).getTenantId()).isEqualTo(999L);
        }

        @Test
        @DisplayName("Auto-generates High Dismissal Rate finding when dismissal rate > 30%")
        void executeEvaluationRun_autoGeneratesHighDismissalRateFinding() {
            List<RecommendationImpression> impressions = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                impressions.add(RecommendationImpression.builder().userId(100L + i).category(RecommendationCategory.JOBS).targetId(1L).createdAt(now).build());
            }
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(impressions);

            // 7 dismissals out of 20 = 35% > 30%
            List<RecommendationFeedback> feedbacks = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                feedbacks.add(RecommendationFeedback.builder().userId(100L + i).feedbackType(FeedbackType.DISMISS).createdAt(now).build());
            }
            when(feedbackRepository.findAll()).thenReturn(feedbacks);
            when(activityRepository.findAll()).thenReturn(List.of());
            when(jobPostingRepository.findAll()).thenReturn(List.of());
            when(evaluationRunRepository.save(any(RecommendationEvaluationRunEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            TriggerEvaluationRequest req = TriggerEvaluationRequest.builder().scope(EvaluationScope.GLOBAL).build();
            governanceService.executeEvaluationRun(req, "system");

            ArgumentCaptor<RecommendationGovernanceFindingEntity> findingCaptor = ArgumentCaptor.forClass(RecommendationGovernanceFindingEntity.class);
            verify(findingRepository, atLeastOnce()).save(findingCaptor.capture());

            boolean hasDismissalFinding = findingCaptor.getAllValues().stream()
                    .anyMatch(f -> f.getFindingType() == GovernanceFindingType.HIGH_DISMISSAL_RATE);
            assertThat(hasDismissalFinding).isTrue();
        }

        @Test
        @DisplayName("Auto-generates Stale Recommendation Rate finding when inactive jobs > 15%")
        void executeEvaluationRun_autoGeneratesStaleFinding() {
            JobPosting closedJob = new JobPosting();
            closedJob.setId(999L);
            closedJob.setStatus("CLOSED");
            when(jobPostingRepository.findAll()).thenReturn(List.of(closedJob));

            List<RecommendationImpression> impressions = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                // 5 impressions pointing to closed job 999L (25% > 15%)
                Long target = i < 5 ? 999L : 1L;
                impressions.add(RecommendationImpression.builder().userId(100L + i).category(RecommendationCategory.JOBS).targetId(target).createdAt(now).build());
            }
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(impressions);
            when(feedbackRepository.findAll()).thenReturn(List.of());
            when(activityRepository.findAll()).thenReturn(List.of());
            when(evaluationRunRepository.save(any(RecommendationEvaluationRunEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            TriggerEvaluationRequest req = TriggerEvaluationRequest.builder().scope(EvaluationScope.GLOBAL).build();
            governanceService.executeEvaluationRun(req, "system");

            ArgumentCaptor<RecommendationGovernanceFindingEntity> findingCaptor = ArgumentCaptor.forClass(RecommendationGovernanceFindingEntity.class);
            verify(findingRepository, atLeastOnce()).save(findingCaptor.capture());

            boolean hasStaleFinding = findingCaptor.getAllValues().stream()
                    .anyMatch(f -> f.getFindingType() == GovernanceFindingType.STALE_RATE_EXCEEDED);
            assertThat(hasStaleFinding).isTrue();
        }

        @Test
        @DisplayName("Auto-generates Data Quality Anomaly finding when incorrect data reports > 5%")
        void executeEvaluationRun_autoGeneratesDataQualityFinding() {
            List<RecommendationImpression> impressions = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                impressions.add(RecommendationImpression.builder().userId(100L + i).category(RecommendationCategory.JOBS).targetId(1L).createdAt(now).build());
            }
            when(impressionRepository.findByCreatedAtBetween(any(), any())).thenReturn(impressions);

            // 2 incorrect data feedbacks out of 20 = 10% > 5%
            List<RecommendationFeedback> feedbacks = List.of(
                    RecommendationFeedback.builder().userId(100L).feedbackType(FeedbackType.INCORRECT_DATA).createdAt(now).build(),
                    RecommendationFeedback.builder().userId(101L).feedbackType(FeedbackType.INCORRECT_DATA).createdAt(now).build()
            );
            when(feedbackRepository.findAll()).thenReturn(feedbacks);
            when(activityRepository.findAll()).thenReturn(List.of());
            when(jobPostingRepository.findAll()).thenReturn(List.of());
            when(evaluationRunRepository.save(any(RecommendationEvaluationRunEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            TriggerEvaluationRequest req = TriggerEvaluationRequest.builder().scope(EvaluationScope.GLOBAL).build();
            governanceService.executeEvaluationRun(req, "system");

            ArgumentCaptor<RecommendationGovernanceFindingEntity> findingCaptor = ArgumentCaptor.forClass(RecommendationGovernanceFindingEntity.class);
            verify(findingRepository, atLeastOnce()).save(findingCaptor.capture());

            boolean hasDataQualityFinding = findingCaptor.getAllValues().stream()
                    .anyMatch(f -> f.getFindingType() == GovernanceFindingType.DATA_QUALITY_ANOMALY);
            assertThat(hasDataQualityFinding).isTrue();
        }

        @Test
        @DisplayName("Audit history records and retrieves paginated governance audit entries")
        void auditHistory_retrievesEntries() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<RecommendationGovernanceAuditEntity> auditPage = new PageImpl<>(List.of(
                    RecommendationGovernanceAuditEntity.builder()
                            .id(1L)
                            .action(GovernanceAuditAction.EVALUATION_TRIGGERED)
                            .entityType("EVALUATION_RUN")
                            .entityId("EVAL-123")
                            .performedBy("superadmin")
                            .timestamp(now)
                            .build()
            ));
            when(auditRepository.findAll(pageable)).thenReturn(auditPage);

            Page<GovernanceAuditEntryDto> audits = governanceService.getAuditHistory(null, pageable);
            assertThat(audits.getTotalElements()).isEqualTo(1);
            assertThat(audits.getContent().get(0).getAction()).isEqualTo(GovernanceAuditAction.EVALUATION_TRIGGERED);
        }

        @Test
        @DisplayName("Findings filtering by ReviewStatus and Severity delegates to repository")
        void getFindings_filtersByStatusAndSeverity() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<RecommendationGovernanceFindingEntity> page = new PageImpl<>(List.of(
                    RecommendationGovernanceFindingEntity.builder()
                            .id(1L)
                            .findingId("FINDING-TEST")
                            .reviewStatus(FindingReviewStatus.CONFIRMED)
                            .severity(FindingSeverity.HIGH)
                            .build()
            ));
            when(findingRepository.findByReviewStatusAndSeverity(FindingReviewStatus.CONFIRMED, FindingSeverity.HIGH, pageable))
                    .thenReturn(page);

            Page<GovernanceFindingDto> findings = governanceService.getFindings(
                    FindingReviewStatus.CONFIRMED, FindingSeverity.HIGH, null, pageable
            );
            assertThat(findings.getTotalElements()).isEqualTo(1);
            assertThat(findings.getContent().get(0).getReviewStatus()).isEqualTo(FindingReviewStatus.CONFIRMED);
        }
    }
}

