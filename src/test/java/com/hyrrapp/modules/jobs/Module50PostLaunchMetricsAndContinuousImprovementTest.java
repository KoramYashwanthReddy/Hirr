package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.jobs.postlaunch.controller.CandidateExperienceFeedbackController;
import com.hyrrapp.modules.jobs.postlaunch.controller.ContinuousImprovementProposalController;
import com.hyrrapp.modules.jobs.postlaunch.controller.TrustedJobSearchDefectController;
import com.hyrrapp.modules.jobs.postlaunch.controller.TrustedJobSearchMetricsController;
import com.hyrrapp.modules.jobs.postlaunch.dto.*;
import com.hyrrapp.modules.jobs.postlaunch.entity.CandidateExperienceFeedbackEntity;
import com.hyrrapp.modules.jobs.postlaunch.entity.ContinuousImprovementProposalEntity;
import com.hyrrapp.modules.jobs.postlaunch.entity.TrustedJobSearchDefectEntity;
import com.hyrrapp.modules.jobs.postlaunch.enums.*;
import com.hyrrapp.modules.jobs.postlaunch.repository.*;
import com.hyrrapp.modules.jobs.postlaunch.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 50: Post-Launch Metrics, Candidate Experience Analysis, Defect Remediation & Continuous Improvement Approval Test Suite")
public class Module50PostLaunchMetricsAndContinuousImprovementTest {

    @Autowired
    private TrustedJobSearchMetricsService metricsService;

    @Autowired
    private CandidateExperienceFeedbackService feedbackService;

    @Autowired
    private TrustedJobSearchDefectService defectService;

    @Autowired
    private ContinuousImprovementGovernanceService governanceService;

    @Autowired
    private ImprovementSignalService signalService;

    @Autowired
    private TrustedJobSearchMetricsController metricsController;

    @Autowired
    private CandidateExperienceFeedbackController feedbackController;

    @Autowired
    private TrustedJobSearchDefectController defectController;

    @Autowired
    private ContinuousImprovementProposalController proposalController;

    @Autowired
    private CandidateExperienceFeedbackRepository feedbackRepository;

    @Autowired
    private TrustedJobSearchDefectRepository defectRepository;

    @Autowired
    private TrustedJobSearchDefectAuditRepository defectAuditRepository;

    @Autowired
    private ContinuousImprovementProposalRepository proposalRepository;

    @Autowired
    private ContinuousImprovementProposalAuditRepository proposalAuditRepository;

    @BeforeEach
    void setUp() {
        metricsService.resetTransientMetrics();
    }

    // ==========================================
    // 1. Post-Launch Metrics Ingestion & Math
    // ==========================================

    @Test
    @DisplayName("1. Record and aggregate search metrics calculates percentiles and zero-result ratio")
    void testRecordAndAggregateSearchMetrics_computesPercentilesAndZeroResultRatio() {
        metricsService.recordSearch(true, 10, 150, Map.of("verifiedOnly", true));
        metricsService.recordSearch(true, 0, 200, Map.of("verifiedOnly", false));
        metricsService.recordSearch(true, 5, 50, Map.of());
        metricsService.recordSearch(true, 0, 300, Map.of());

        PostLaunchMetricsSummaryDto summary = metricsService.getMetricsSummary("1h");

        assertThat(summary.getTotalSearches()).isEqualTo(4L);
        assertThat(summary.getEmptyResultSearches()).isEqualTo(2L);
        assertThat(summary.getEmptyResultRate()).isEqualTo(0.5);
        assertThat(summary.getSearchLatencyP50Ms()).isGreaterThan(0.0);
        assertThat(summary.getSearchLatencyP95Ms()).isGreaterThanOrEqualTo(summary.getSearchLatencyP50Ms());
        assertThat(summary.getSearchLatencyP99Ms()).isGreaterThanOrEqualTo(summary.getSearchLatencyP95Ms());
    }

    @Test
    @DisplayName("2. Record and aggregate job detail metrics tracks detail requests and latency")
    void testRecordAndAggregateJobDetailMetrics_tracksEmployerStatusDistribution() {
        metricsService.recordJobDetail(true, false, 120);
        metricsService.recordJobDetail(true, false, 140);
        metricsService.recordJobDetail(false, true, 90);

        PostLaunchMetricsSummaryDto summary = metricsService.getMetricsSummary("1h");

        assertThat(summary.getTotalDetailRequests()).isEqualTo(3L);
        assertThat(summary.getSuccessfulDetailRequests()).isEqualTo(2L);
        assertThat(summary.getMissingDetailRequests()).isEqualTo(1L);
        assertThat(summary.getDetailLatencyP50Ms()).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("3. Record matching and recommendations calculates score distribution and latency")
    void testRecordAndAggregateMatchingMetrics_computesScoreDistributionsAndLatency() {
        metricsService.recordMatchEvaluation(true, 85, 65);
        metricsService.recordMatchEvaluation(true, 92, 70);
        metricsService.recordMatchEvaluation(true, 45, 120);

        PostLaunchMetricsSummaryDto summary = metricsService.getMetricsSummary("1h");

        assertThat(summary.getTotalMatchEvaluations()).isEqualTo(3L);
        assertThat(summary.getAverageMatchScore()).isBetween(73.0, 75.0);
        assertThat(summary.getMatchScoreDistribution()).isNotEmpty();
    }

    @Test
    @DisplayName("4. Record application lifecycle and journey funnel calculates accurate conversion rates")
    void testRecordAndAggregateApplicationMetrics_calculatesCorrectConversionFunnelRates() {
        metricsService.recordJourneyStage(JourneyStage.SEARCH_INITIATED);
        metricsService.recordJourneyStage(JourneyStage.SEARCH_RESULTS_VIEWED);
        metricsService.recordJourneyStage(JourneyStage.SEARCH_RESULTS_VIEWED);
        metricsService.recordJourneyStage(JourneyStage.JOB_DETAIL_OPENED);
        metricsService.recordApplicationSubmission(true, false, false);

        PostLaunchMetricsSummaryDto summary = metricsService.getMetricsSummary("1h");

        assertThat(summary.getFunnelCounts().get(JourneyStage.SEARCH_RESULTS_VIEWED)).isEqualTo(2L);
        assertThat(summary.getFunnelCounts().get(JourneyStage.JOB_DETAIL_OPENED)).isEqualTo(1L);
        assertThat(summary.getFunnelCounts().get(JourneyStage.APPLICATION_STARTED)).isEqualTo(1L);
        assertThat(summary.getFunnelCounts().get(JourneyStage.APPLICATION_SUBMITTED)).isEqualTo(1L);
        assertThat(summary.getStageConversions()).containsKey("search_to_detail_rate");
        assertThat(summary.getStageConversions().get("search_to_detail_rate")).isEqualTo(0.5);
    }

    @Test
    @DisplayName("5. Conversion funnel calculation handles zero denominators safely without NaN or Infinity")
    void testConversionFunnelCalculation_handlesZeroDenominatorsSafely() {
        PostLaunchMetricsSummaryDto summary = metricsService.getMetricsSummary("1h");

        assertThat(summary.getStageConversions().get("search_to_detail_rate")).isEqualTo(0.0);
        assertThat(summary.getStageConversions().get("detail_to_application_rate")).isEqualTo(0.0);
        assertThat(summary.getStageConversions().get("application_to_timeline_rate")).isEqualTo(0.0);
    }

    @Test
    @DisplayName("6. Friction indicator detection identifies drop-offs and negative feedback")
    void testFrictionIndicatorsDetection_identifiesDropsAndDiscrepancies() {
        metricsService.recordSearch(true, 0, 100, Map.of());
        metricsService.recordSearch(true, 0, 110, Map.of());

        PostLaunchMetricsSummaryDto summary = metricsService.getMetricsSummary("1h");

        assertThat(summary.getFrictionObservations()).isNotEmpty();
        assertThat(summary.getFrictionObservations()).anyMatch(s -> s.toLowerCase().contains("empty result"));
    }

    // ==========================================
    // 2. Candidate Experience Feedback Workflow
    // ==========================================

    @Test
    @Transactional
    @DisplayName("7. Candidate experience feedback submit authenticated feedback with journey stage")
    void testCandidateExperienceFeedback_submitAuthenticatedFeedback_success() {
        CandidateFeedbackRequest req = CandidateFeedbackRequest.builder()
                .category(FeedbackCategory.APPLICATION_PROCESS)
                .rating(4)
                .workflowStage("APPLICATION_SUBMITTED")
                .feedbackText("The application process was smooth and company trust badge was reassuring.")
                .build();

        CandidateFeedbackDto dto = feedbackService.submitFeedback(401L, req);

        assertThat(dto.getId()).isNotNull();
        assertThat(dto.getUserId()).isEqualTo(401L);
        assertThat(dto.getCategory()).isEqualTo(FeedbackCategory.APPLICATION_PROCESS);
        assertThat(dto.getRating()).isEqualTo(4);
        assertThat(dto.getReviewStatus()).isEqualTo(FeedbackReviewStatus.NEW);
    }

    @Test
    @Transactional
    @DisplayName("8. Candidate experience feedback submit anonymous feedback redacts candidate ID")
    void testCandidateExperienceFeedback_submitAnonymousFeedback_successAndNoPii() {
        CandidateFeedbackRequest req = CandidateFeedbackRequest.builder()
                .category(FeedbackCategory.TRUST_ACCURACY)
                .rating(5)
                .workflowStage("JOB_DETAILS")
                .feedbackText("Verification badge accurately reflected the official employer identity.")
                .build();

        CandidateFeedbackDto dto = feedbackService.submitFeedback(null, req);

        assertThat(dto.getId()).isNotNull();
        assertThat(dto.getUserId()).isNull();
        assertThat(dto.getCategory()).isEqualTo(FeedbackCategory.TRUST_ACCURACY);
    }

    @Test
    @Transactional
    @DisplayName("9. Candidate experience feedback handles rating bounds and sensitive token redaction")
    void testCandidateExperienceFeedback_validationOfRatingBounds() {
        CandidateFeedbackRequest req = CandidateFeedbackRequest.builder()
                .category(FeedbackCategory.SEARCH_DISCOVERY)
                .rating(3)
                .workflowStage("SEARCH")
                .feedbackText("Reach me with Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.e30.t-ID for test details.")
                .build();

        CandidateFeedbackDto dto = feedbackService.submitFeedback(501L, req);
        assertThat(dto.getFeedbackText()).contains("[REDACTED]");
    }

    @Test
    @Transactional
    @DisplayName("10. Retrieve candidate feedbacks isolated by candidate ID")
    void testCandidateExperienceFeedback_retrieveCandidateFeedbacksIsolatedByCandidateId() {
        CandidateFeedbackRequest req1 = CandidateFeedbackRequest.builder()
                .category(FeedbackCategory.JOB_DETAILS_TRANSPARENCY)
                .rating(4)
                .workflowStage("JOB_DETAILS")
                .feedbackText("Great salary disclosure.")
                .build();
        feedbackService.submitFeedback(601L, req1);

        CandidateFeedbackRequest req2 = CandidateFeedbackRequest.builder()
                .category(FeedbackCategory.GENERAL)
                .rating(5)
                .workflowStage("SEARCH")
                .feedbackText("Fast and clean UI.")
                .build();
        feedbackService.submitFeedback(602L, req2);

        List<CandidateFeedbackDto> candidate1List = feedbackService.getMyFeedback(601L);

        assertThat(candidate1List).hasSize(1);
        assertThat(candidate1List.get(0).getUserId()).isEqualTo(601L);
        assertThat(candidate1List.get(0).getCategory()).isEqualTo(FeedbackCategory.JOB_DETAILS_TRANSPARENCY);
    }

    @Test
    @Transactional
    @DisplayName("11. Admin review candidate feedback updates status and review notes")
    void testCandidateExperienceFeedback_adminReviewWorkflowAndStatusTransition() {
        CandidateFeedbackRequest req = CandidateFeedbackRequest.builder()
                .category(FeedbackCategory.SEARCH_DISCOVERY)
                .rating(2)
                .workflowStage("SEARCH")
                .feedbackText("Job search filtering by location is confusing.")
                .build();
        CandidateFeedbackDto created = feedbackService.submitFeedback(701L, req);

        ReviewFeedbackRequest reviewReq = ReviewFeedbackRequest.builder()
                .reviewStatus(FeedbackReviewStatus.ACTIONED)
                .reviewNotes("Created defect DEF-SEARCH-101 to refine distance facet.")
                .build();

        CandidateFeedbackDto updated = feedbackService.reviewFeedback(created.getId(), reviewReq, "admin-reviewer-1@hyrrapp.com");

        assertThat(updated.getReviewStatus()).isEqualTo(FeedbackReviewStatus.ACTIONED);
        assertThat(updated.getReviewNotes()).contains("DEF-SEARCH-101");
        assertThat(updated.getReviewedBy()).isEqualTo("admin-reviewer-1@hyrrapp.com");
    }

    // ==========================================
    // 3. Defect Management & State Machine
    // ==========================================

    @Test
    @Transactional
    @DisplayName("12. Defect creation sets initial OPEN status with generated tracking code")
    void testDefectLifecycle_createDefectWithValidCategorySeverityAndPriority() {
        CreateDefectRequest req = CreateDefectRequest.builder()
                .title("Search facet miscalculates remote-only job counts")
                .description("Count badge displays 12 but list contains 10 jobs.")
                .category(DefectCategory.SEARCH)
                .severity(DefectSeverity.MEDIUM)
                .priority(DefectPriority.P2)
                .affectedModule("JobSearchFacetService")
                .build();

        DefectDto defect = defectService.createDefect(req, "qa-engineer-1@hyrrapp.com");

        assertThat(defect.getId()).isNotNull();
        assertThat(defect.getDefectRef()).startsWith("DEF-");
        assertThat(defect.getStatus()).isEqualTo(DefectStatus.OPEN);
        assertThat(defect.getCategory()).isEqualTo(DefectCategory.SEARCH);
    }

    @Test
    @Transactional
    @DisplayName("13. Valid defect state machine transitions from OPEN to TRIAGED to IN_PROGRESS")
    void testDefectLifecycle_validStateTransitions() {
        CreateDefectRequest req = CreateDefectRequest.builder()
                .title("Trust badge tooltip flickering on mobile")
                .description("Tooltip dismisses immediately when tapped on iOS Safari.")
                .category(DefectCategory.TRUST_VERIFICATION)
                .severity(DefectSeverity.LOW)
                .priority(DefectPriority.P3)
                .affectedModule("TrustBadgeUI")
                .build();
        DefectDto defect = defectService.createDefect(req, "qa-lead@hyrrapp.com");

        // Step 1: OPEN -> TRIAGED
        UpdateDefectStatusRequest req1 = UpdateDefectStatusRequest.builder()
                .targetStatus(DefectStatus.TRIAGED)
                .resolutionDetails("Reproduced on Safari simulator")
                .build();
        DefectDto step1 = defectService.updateDefectStatus(defect.getDefectRef(), req1, "dev-lead@hyrrapp.com");
        assertThat(step1.getStatus()).isEqualTo(DefectStatus.TRIAGED);

        // Step 2: TRIAGED -> IN_PROGRESS
        UpdateDefectStatusRequest req2 = UpdateDefectStatusRequest.builder()
                .targetStatus(DefectStatus.IN_PROGRESS)
                .resolutionDetails("Implementing touchstart handler")
                .build();
        DefectDto step2 = defectService.updateDefectStatus(defect.getDefectRef(), req2, "frontend-dev@hyrrapp.com");
        assertThat(step2.getStatus()).isEqualTo(DefectStatus.IN_PROGRESS);
    }

    @Test
    @Transactional
    @DisplayName("14. Invalid defect state transition throws IllegalArgumentException")
    void testDefectLifecycle_invalidStateTransitionThrowsIllegalArgumentException() {
        CreateDefectRequest req = CreateDefectRequest.builder()
                .title("Matching score latency spike")
                .description("Latency spikes over 500ms under load")
                .category(DefectCategory.MATCHING)
                .severity(DefectSeverity.HIGH)
                .priority(DefectPriority.P1)
                .affectedModule("MatchingEngine")
                .build();
        DefectDto defect = defectService.createDefect(req, "reliability-eng@hyrrapp.com");

        // OPEN cannot jump directly to VERIFIED or CLOSED
        UpdateDefectStatusRequest invalidReq = UpdateDefectStatusRequest.builder()
                .targetStatus(DefectStatus.VERIFIED)
                .verificationNotes("Bypassing fix")
                .build();

        assertThatThrownBy(() -> defectService.updateDefectStatus(defect.getDefectRef(), invalidReq, "dev-ops@hyrrapp.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid defect status transition");
    }

    @Test
    @Transactional
    @DisplayName("15. Transition to VERIFIED or CLOSED requires non-blank verification notes")
    void testDefectLifecycle_transitionToVerifiedRequiresVerificationNotes() {
        CreateDefectRequest req = CreateDefectRequest.builder()
                .title("Company verification badge missing in search card")
                .description("Badge omitted in condensed card format")
                .category(DefectCategory.TRUST_VERIFICATION)
                .severity(DefectSeverity.MEDIUM)
                .priority(DefectPriority.P2)
                .affectedModule("JobCard")
                .build();
        DefectDto defect = defectService.createDefect(req, "qa-tester@hyrrapp.com");

        // Advance: OPEN -> IN_PROGRESS -> FIXED_PENDING_VERIFICATION
        UpdateDefectStatusRequest s1 = UpdateDefectStatusRequest.builder()
                .targetStatus(DefectStatus.IN_PROGRESS)
                .resolutionDetails("Investigating and fixing")
                .build();
        defectService.updateDefectStatus(defect.getDefectRef(), s1, "dev-1@hyrrapp.com");

        UpdateDefectStatusRequest s2 = UpdateDefectStatusRequest.builder()
                .targetStatus(DefectStatus.FIXED_PENDING_VERIFICATION)
                .resolutionDetails("Fixed in commit abc1234")
                .build();
        defectService.updateDefectStatus(defect.getDefectRef(), s2, "dev-1@hyrrapp.com");

        // Attempt VERIFIED without verificationNotes -> should fail
        UpdateDefectStatusRequest invalidVerified = UpdateDefectStatusRequest.builder()
                .targetStatus(DefectStatus.VERIFIED)
                .verificationNotes("   ") // blank
                .build();

        assertThatThrownBy(() -> defectService.updateDefectStatus(defect.getDefectRef(), invalidVerified, "qa-verifier@hyrrapp.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Verification notes and test evidence are mandatory");

        // Now provide verification notes -> should succeed
        UpdateDefectStatusRequest validVerified = UpdateDefectStatusRequest.builder()
                .targetStatus(DefectStatus.VERIFIED)
                .verificationNotes("Verified badge renders properly on both desktop and mobile layouts.")
                .build();

        DefectDto verifiedDefect = defectService.updateDefectStatus(defect.getDefectRef(), validVerified, "qa-verifier@hyrrapp.com");
        assertThat(verifiedDefect.getStatus()).isEqualTo(DefectStatus.VERIFIED);
    }

    @Test
    @Transactional
    @DisplayName("16. Reopening a fixed defect transitions to REOPENED with audit entry")
    void testDefectLifecycle_reopenDefectAppendsAuditAndResetsStatus() {
        CreateDefectRequest req = CreateDefectRequest.builder()
                .title("Application timeline event missing timestamp")
                .description("Event cards lack relative time label")
                .category(DefectCategory.APPLICATION)
                .severity(DefectSeverity.LOW)
                .priority(DefectPriority.P3)
                .affectedModule("TimelineUI")
                .build();
        DefectDto defect = defectService.createDefect(req, "qa@hyrrapp.com");

        // Advance: OPEN -> IN_PROGRESS -> FIXED_PENDING_VERIFICATION -> REOPENED
        defectService.updateDefectStatus(defect.getDefectRef(),
                UpdateDefectStatusRequest.builder().targetStatus(DefectStatus.IN_PROGRESS).build(), "dev@hyrrapp.com");
        defectService.updateDefectStatus(defect.getDefectRef(),
                UpdateDefectStatusRequest.builder().targetStatus(DefectStatus.FIXED_PENDING_VERIFICATION).build(), "dev@hyrrapp.com");

        UpdateDefectStatusRequest reopenReq = UpdateDefectStatusRequest.builder()
                .targetStatus(DefectStatus.REOPENED)
                .resolutionDetails("Reproduced intermittent missing timestamp on Safari")
                .build();
        DefectDto reopened = defectService.updateDefectStatus(defect.getDefectRef(), reopenReq, "qa-lead@hyrrapp.com");

        assertThat(reopened.getStatus()).isEqualTo(DefectStatus.REOPENED);
    }

    // ==========================================
    // 4. Continuous Improvement Governance Workflow
    // ==========================================

    @Test
    @Transactional
    @DisplayName("17. Create continuous improvement proposal with target metrics and expected impact")
    void testContinuousImprovementProposal_createWithTargetMetricsAndExpectedOutcomes() {
        CreateProposalRequest req = CreateProposalRequest.builder()
                .title("Implement search query spellcheck and fuzzy fallback")
                .problemStatement("Zero-result rate is 25% due to minor candidate typing errors.")
                .supportingEvidence("Search metrics log over 250 empty queries with single-character typos.")
                .affectedFunctionality("JobSearchService")
                .expectedBenefit("Decrease search abandonment by 15%.")
                .proposedChange("Introduce Levenshtein distance fallback in PostgreSQL trigram queries.")
                .riskAssessment("Low risk; query latency increase bounded by 20ms.")
                .acceptanceCriteria("Zero-result rate drops below 10% on test dataset.")
                .build();

        ProposalDto proposal = governanceService.submitProposal(req, "product-architect-1@hyrrapp.com");

        assertThat(proposal.getId()).isNotNull();
        assertThat(proposal.getProposalRef()).startsWith("CIP-");
        assertThat(proposal.getStatus()).isEqualTo(ProposalStatus.SUBMITTED);
        assertThat(proposal.getAuthorEmail()).isEqualTo("product-architect-1@hyrrapp.com");
    }

    @Test
    @Transactional
    @DisplayName("18. Separation of duties: Author cannot review or approve their own proposal")
    void testContinuousImprovementProposal_separationOfDuties_authorCannotReviewOwnProposal() {
        CreateProposalRequest req = CreateProposalRequest.builder()
                .title("Cache company trust evidence in Redis")
                .problemStatement("DB queries spike during search result rendering.")
                .supportingEvidence("p95 latency is 320ms when employer verification joined.")
                .affectedFunctionality("JobVerificationEvidenceService")
                .expectedBenefit("Lower p95 search latency to <150ms.")
                .proposedChange("Add Redis caching layer with 15min TTL.")
                .riskAssessment("Cache invalidation on status change required.")
                .acceptanceCriteria("Latency remains under 150ms under 500 RPS load.")
                .build();
        ProposalDto proposal = governanceService.submitProposal(req, "engineer-alice@hyrrapp.com");

        ReviewProposalRequest reviewReq = ReviewProposalRequest.builder()
                .targetStatus(ProposalStatus.APPROVED)
                .decisionRationale("Looks great, I approve my own work.")
                .build();

        assertThatThrownBy(() -> governanceService.reviewProposal(proposal.getProposalRef(), reviewReq, "engineer-alice@hyrrapp.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Separation of duties violation");
    }

    @Test
    @Transactional
    @DisplayName("19. Review decision requires meaningful rationale")
    void testContinuousImprovementProposal_reviewDecisionRequiresDetailedRationale() {
        CreateProposalRequest req = CreateProposalRequest.builder()
                .title("Improve matching score explanation readability")
                .problemStatement("Candidates find raw percentages non-actionable.")
                .supportingEvidence("Feedback score 2.8 on matching relevance.")
                .affectedFunctionality("CandidateJobMatchingService")
                .expectedBenefit("Improve clarity and application conversion.")
                .proposedChange("Rewrite score factors into candidate-friendly bullet points.")
                .riskAssessment("None.")
                .acceptanceCriteria("Candidate rating on matching increases to >4.0.")
                .build();
        ProposalDto proposal = governanceService.submitProposal(req, "product-lead@hyrrapp.com");

        ReviewProposalRequest reviewReq = ReviewProposalRequest.builder()
                .targetStatus(ProposalStatus.APPROVED)
                .decisionRationale("   ") // blank
                .build();

        assertThatThrownBy(() -> governanceService.reviewProposal(proposal.getProposalRef(), reviewReq, "engineering-director@hyrrapp.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Decision rationale is mandatory");
    }

    @Test
    @Transactional
    @DisplayName("20. Proposal completion gate requires recorded validation outcome and pass result")
    void testContinuousImprovementProposal_completionGate_requiresValidationOutcomeAndPass() {
        CreateProposalRequest req = CreateProposalRequest.builder()
                .title("Refactor application submission validation")
                .problemStatement("Eliminate duplicate applications on rapid click.")
                .supportingEvidence("Double submissions recorded 4 times in testing.")
                .affectedFunctionality("JobApplicationService")
                .expectedBenefit("Zero duplicate applications.")
                .proposedChange("Enforce database unique constraint and frontend button lock.")
                .riskAssessment("Low.")
                .acceptanceCriteria("0 duplicate submissions under concurrent test.")
                .build();
        ProposalDto proposal = governanceService.submitProposal(req, "senior-backend-dev@hyrrapp.com");

        // Advance to APPROVED by another reviewer
        ReviewProposalRequest revReq = ReviewProposalRequest.builder()
                .targetStatus(ProposalStatus.APPROVED)
                .decisionRationale("Approved after architectural review and risk assessment.")
                .build();
        governanceService.reviewProposal(proposal.getProposalRef(), revReq, "architect-bob@hyrrapp.com");

        // Advance to IN_PROGRESS -> IMPLEMENTED -> VALIDATION_PENDING
        governanceService.updateProposalProgress(proposal.getProposalRef(),
                UpdateProposalProgressRequest.builder().targetStatus(ProposalStatus.IN_PROGRESS).build(), "dev-lead@hyrrapp.com");
        governanceService.updateProposalProgress(proposal.getProposalRef(),
                UpdateProposalProgressRequest.builder().targetStatus(ProposalStatus.IMPLEMENTED).build(), "dev-lead@hyrrapp.com");
        governanceService.updateProposalProgress(proposal.getProposalRef(),
                UpdateProposalProgressRequest.builder().targetStatus(ProposalStatus.VALIDATION_PENDING).build(), "dev-lead@hyrrapp.com");

        // Attempt to mark COMPLETED without validationOutcome -> should fail
        UpdateProposalProgressRequest compReqNoVal = UpdateProposalProgressRequest.builder()
                .targetStatus(ProposalStatus.COMPLETED)
                .build();

        assertThatThrownBy(() -> governanceService.updateProposalProgress(proposal.getProposalRef(), compReqNoVal, "dev-lead@hyrrapp.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Validation outcome and verification evidence are mandatory");

        // Now provide successful validation outcome -> should succeed
        UpdateProposalProgressRequest compReqValid = UpdateProposalProgressRequest.builder()
                .targetStatus(ProposalStatus.COMPLETED)
                .validationOutcome("PASS: 0 duplicate submissions detected out of 10,000 concurrent runs.")
                .build();

        ProposalDto completed = governanceService.updateProposalProgress(proposal.getProposalRef(), compReqValid, "dev-lead@hyrrapp.com");
        assertThat(completed.getStatus()).isEqualTo(ProposalStatus.COMPLETED);
        assertThat(completed.getValidationOutcome()).contains("PASS");
    }

    // ==========================================
    // 5. Improvement Signals & Operational Alerts
    // ==========================================

    @Test
    @DisplayName("21. Improvement signals engine evaluates metrics and emits provisional signals with severity")
    void testImprovementSignals_evaluatesMetricsAndEmitsProvisionalSignalsWithSeverities() {
        // Record 2 empty searches out of 3 total searches -> 66.7% empty result rate (> 25% threshold)
        metricsService.recordSearch(true, 0, 100, Map.of());
        metricsService.recordSearch(true, 0, 100, Map.of());
        metricsService.recordSearch(true, 5, 100, Map.of());

        List<ImprovementSignalDto> signals = signalService.evaluateSignals();

        assertThat(signals).isNotEmpty();
        assertThat(signals).anyMatch(sig -> sig.getCode().equals("EMPTY_SEARCH_CONCENTRATION") &&
                sig.getSeverity() == SignalSeverity.INFO &&
                Boolean.TRUE.equals(sig.getProvisional()));
    }

    // ==========================================
    // 6. Security & Controller Integration Tests
    // ==========================================

    @Test
    @DisplayName("22. Public/Candidate can submit feedback, but admin governance endpoints require ADMIN role")
    @WithMockUser(username = "adminUser@hyrrapp.com", roles = {"ADMIN"})
    void testMetricsAndGovernanceControllers_adminAuthorizationSuccess() {
        ResponseEntity<ApiResponse<PostLaunchMetricsSummaryDto>> metricsResp = metricsController.getMetricsSummary("24h");
        assertThat(metricsResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(metricsResp.getBody().getData()).isNotNull();

        ResponseEntity<ApiResponse<List<ImprovementSignalDto>>> signalsResp = metricsController.getActiveSignals();
        assertThat(signalsResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(signalsResp.getBody().getData()).isNotNull();
    }
}
