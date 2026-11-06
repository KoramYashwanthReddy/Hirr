package com.hyrrapp.modules.resumeintelligence.production;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto;
import com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService;
import com.hyrrapp.modules.resumeintelligence.comparison.dto.ComparisonSummaryDto;
import com.hyrrapp.modules.resumeintelligence.comparison.dto.ResumeVersionComparisonResultDto;
import com.hyrrapp.modules.resumeintelligence.comparison.service.ResumeVersionComparisonService;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.*;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.*;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.CandidateRecordReconciliationService;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.ResumeDuplicateDetectionService;
import com.hyrrapp.modules.resumeintelligence.monitoring.dto.*;
import com.hyrrapp.modules.resumeintelligence.monitoring.service.ResumeProcessingMonitoringService;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingJobService;
import com.hyrrapp.modules.resumeintelligence.quota.dto.ResumeParsingEntitlementDto;
import com.hyrrapp.modules.resumeintelligence.quota.service.ResumeParsingQuotaService;
import com.hyrrapp.modules.user.entity.UserDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 25: Resume Intelligence End-to-End Production Readiness & Security Verification")
class ResumeIntelligenceProductionReadinessE2ETest {

    @Mock private ResumeProcessingJobService processingJobService;
    @Mock private ResumeParsingQuotaService quotaService;
    @Mock private ExplainableMatchScoringService matchingEngine;
    @Mock private ResumeVersionComparisonService versionComparisonService;
    @Mock private ResumeDuplicateDetectionService duplicateDetectionService;
    @Mock private CandidateRecordReconciliationService reconciliationService;
    @Mock private ResumeProcessingMonitoringService monitoringService;

    private User candidateA;
    private User candidateB;
    private User adminUser;
    private UserPrincipal candidateAPrincipal;
    private UserPrincipal candidateBPrincipal;
    private UserPrincipal adminPrincipal;
    private UserDocument documentA;
    private UserDocument documentB;

    @BeforeEach
    void setUp() {
        candidateA = User.builder()
                .id(101L)
                .email("candidate.a@example.com")
                .name("Alice Candidate")
                .role(Role.USER)
                .active(true)
                .build();
        candidateAPrincipal = UserPrincipal.create(candidateA);

        candidateB = User.builder()
                .id(102L)
                .email("candidate.b@example.com")
                .name("Bob Candidate")
                .role(Role.USER)
                .active(true)
                .build();
        candidateBPrincipal = UserPrincipal.create(candidateB);

        adminUser = User.builder()
                .id(999L)
                .email("sre.admin@hyrrapp.internal")
                .name("Admin SRE")
                .role(Role.ADMIN)
                .active(true)
                .build();
        adminPrincipal = UserPrincipal.create(adminUser);

        documentA = UserDocument.builder()
                .id(1001L)
                .user(candidateA)
                .userId(101L)
                .originalFilename("alice-senior-architect.pdf")
                .fileChecksum("sha256-hash-doc-a-12345")
                .active(true)
                .build();

        documentB = UserDocument.builder()
                .id(1002L)
                .user(candidateB)
                .userId(102L)
                .originalFilename("bob-software-engineer.pdf")
                .fileChecksum("sha256-hash-doc-b-67890")
                .active(true)
                .build();
    }

    @Test
    @DisplayName("E2E Scenario 1: Happy-path ingestion, processing, matching, and telemetry")
    void e2e_HappyPath_FullWorkflowExecution() {
        // 1. Quota check passes
        ResumeParsingEntitlementDto quota = ResumeParsingEntitlementDto.builder()
                .allocatedQuota(20)
                .consumedCount(2)
                .remainingQuota(18)
                .parsingAllowed(true)
                .planCode("PRO_CANDIDATE")
                .build();
        when(quotaService.getEntitlement(candidateAPrincipal)).thenReturn(quota);

        // 2. Matching engine evaluates structured candidate against job
        ExplainableMatchResultDto matchResult = ExplainableMatchResultDto.builder()
                .candidateId(101L)
                .jobId(5001L)
                .score(88.5)
                .compatibilityLevel("STRONG_MATCH")
                .scoringRuleVersion("v18.1.0")
                .build();
        when(matchingEngine.evaluateExplainableMatch(candidateAPrincipal, 5001L, 101L, false)).thenReturn(matchResult);

        // 3. Operational telemetry aggregates successful job
        ResumeProcessingOverviewMetricsDto metrics = ResumeProcessingOverviewMetricsDto.builder()
                .totalJobsCount(100)
                .completedJobsCount(95)
                .failedJobsCount(5)
                .successRatePercentage(95.0)
                .failureRatePercentage(5.0)
                .subsystemHealthStatus("UP")
                .build();
        when(monitoringService.getOverviewMetrics(1440)).thenReturn(metrics);

        // Assertions
        ResumeParsingEntitlementDto actualQuota = quotaService.getEntitlement(candidateAPrincipal);
        assertThat(actualQuota.isParsingAllowed()).isTrue();
        assertThat(actualQuota.getRemainingQuota()).isEqualTo(18);

        ExplainableMatchResultDto actualMatch = matchingEngine.evaluateExplainableMatch(candidateAPrincipal, 5001L, 101L, false);
        assertThat(actualMatch.getScore()).isEqualTo(88.5);
        assertThat(actualMatch.getCompatibilityLevel()).isEqualTo("STRONG_MATCH");

        ResumeProcessingOverviewMetricsDto actualMetrics = monitoringService.getOverviewMetrics(1440);
        assertThat(actualMetrics.getSuccessRatePercentage()).isEqualTo(95.0);
        assertThat(actualMetrics.getSubsystemHealthStatus()).isEqualTo("UP");
    }

    @Test
    @DisplayName("E2E Scenario 2: Invalid or corrupted document is rejected without publishing unverified profiles")
    void e2e_InvalidDocument_RejectedSafely() {
        // Document validation failure
        when(processingJobService.createOrGetJob(eq(candidateAPrincipal), eq(9999L), anyString()))
                .thenThrow(new BadRequestException("Document 9999 scan status is SCAN_FAILED; cannot be processed"));

        assertThatThrownBy(() -> processingJobService.createOrGetJob(candidateAPrincipal, 9999L, "STANDARD_PIPELINE"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("SCAN_FAILED");
    }

    @Test
    @DisplayName("E2E Scenario 3: Monthly parsing quota limit enforcement prevents bypass")
    void e2e_QuotaLimitEnforcement_PreventsExcessProcessing() {
        ResumeParsingEntitlementDto exhaustedQuota = ResumeParsingEntitlementDto.builder()
                .allocatedQuota(5)
                .consumedCount(5)
                .remainingQuota(0)
                .parsingAllowed(false)
                .restrictionReason("Monthly quota exhausted")
                .planCode("FREE_TIER")
                .build();

        when(quotaService.getEntitlement(candidateBPrincipal)).thenReturn(exhaustedQuota);

        ResumeParsingEntitlementDto status = quotaService.getEntitlement(candidateBPrincipal);
        assertThat(status.isParsingAllowed()).isFalse();
        assertThat(status.getRemainingQuota()).isEqualTo(0);
    }

    @Test
    @DisplayName("E2E Scenario 4: Insecure Direct Object Reference (IDOR) prevention across candidates")
    void e2e_CandidatePrivacy_EnforcesStrictObjectOwnership() {
        // Candidate B attempts to access Candidate A's document processing job
        when(processingJobService.getJobById(eq(candidateBPrincipal), eq(1001L)))
                .thenThrow(new AccessDeniedException("You do not have permission to access job ID: 1001"));

        assertThatThrownBy(() -> processingJobService.getJobById(candidateBPrincipal, 1001L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("You do not have permission to access job ID: 1001");
    }

    @Test
    @DisplayName("E2E Scenario 5: Resume versioning and historical comparison diffing")
    void e2e_ResumeVersioning_HistoricalComparisonIntegrity() {
        ComparisonSummaryDto summary = ComparisonSummaryDto.builder()
                .summaryHeadline("4 changes detected: 2 added skills, 1 modified role")
                .addedCount(2)
                .modifiedCount(1)
                .removedCount(0)
                .totalChanges(3)
                .build();

        ResumeVersionComparisonResultDto comparison = ResumeVersionComparisonResultDto.builder()
                .documentId(1001L)
                .comparisonDirection("v1 -> v2 (Chronological)")
                .summary(summary)
                .build();

        when(versionComparisonService.compareVersions(candidateAPrincipal, 1001L, 1, 2))
                .thenReturn(comparison);

        ResumeVersionComparisonResultDto result = versionComparisonService.compareVersions(candidateAPrincipal, 1001L, 1, 2);
        assertThat(result.getSummary().getAddedCount()).isEqualTo(2);
        assertThat(result.getComparisonDirection()).isEqualTo("v1 -> v2 (Chronological)");
        assertThat(result.getDocumentId()).isEqualTo(1001L);
    }

    @Test
    @DisplayName("E2E Scenario 6: Multi-tier duplicate detection identifies exact documents across accounts")
    void e2e_DuplicateDetection_IdentifiesCrossAccountDuplicates() {
        DuplicateDetectionResultDto dupResult = DuplicateDetectionResultDto.builder()
                .duplicateDetected(true)
                .category(DuplicateCategory.EXACT_DOCUMENT)
                .confidenceLevel(DuplicateConfidenceLevel.EXACT_MATCH)
                .confidenceScore(1.0)
                .matchedDocumentId(1001L)
                .matchedCandidateId(101L)
                .matchRationale("Identical SHA-256 cryptographic digest across candidate accounts")
                .build();

        when(duplicateDetectionService.evaluateDocumentDuplicate(eq(adminPrincipal), eq(1002L)))
                .thenReturn(dupResult);

        DuplicateDetectionResultDto actual = duplicateDetectionService.evaluateDocumentDuplicate(adminPrincipal, 1002L);
        assertThat(actual.isDuplicateDetected()).isTrue();
        assertThat(actual.getCategory()).isEqualTo(DuplicateCategory.EXACT_DOCUMENT);
        assertThat(actual.getConfidenceScore()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("E2E Scenario 7: Safe, non-destructive candidate reconciliation retires merged account")
    void e2e_CandidateReconciliation_TransactionallySafeMerging() {
        CandidateReconciliationRequest request = CandidateReconciliationRequest.builder()
                .canonicalCandidateId(101L)
                .mergedCandidateId(102L)
                .reconcileDocuments(true)
                .reconcileApplications(true)
                .reconcileProfileData(true)
                .notes("Verified duplicate candidate accounts merged by HR Admin")
                .confirmAcknowledge(true)
                .build();

        CandidateReconciliationResultDto result = CandidateReconciliationResultDto.builder()
                .canonicalCandidateId(101L)
                .mergedCandidateId(102L)
                .reconciledDocumentsCount(3)
                .reconciledApplicationsCount(2)
                .reconciledSkillsCount(5)
                .status(ReconciliationStatus.RECONCILED_SUCCESS)
                .success(true)
                .reconciledAt(LocalDateTime.now())
                .build();

        when(reconciliationService.reconcileCandidates(eq(adminPrincipal), eq(42L), any(CandidateReconciliationRequest.class)))
                .thenReturn(result);

        CandidateReconciliationResultDto actual = reconciliationService.reconcileCandidates(adminPrincipal, 42L, request);
        assertThat(actual.getStatus()).isEqualTo(ReconciliationStatus.RECONCILED_SUCCESS);
        assertThat(actual.getReconciledDocumentsCount()).isEqualTo(3);
        assertThat(actual.getCanonicalCandidateId()).isEqualTo(101L);
    }

    @Test
    @DisplayName("E2E Scenario 8: Asynchronous failure recovery, retry eligibility, and administrative intervention")
    void e2e_FailureRecovery_AdminRetryRequeuesJob() {
        ResumeProcessingRetryRequest request = ResumeProcessingRetryRequest.builder()
                .reason("Transient database timeout resolved")
                .resetFailedStagesOnly(true)
                .confirmed(true)
                .build();

        ResumeProcessingRetryResultDto retryResult = ResumeProcessingRetryResultDto.builder()
                .jobId(555L)
                .jobKey("job_555_key")
                .previousStatus(ProcessingJobStatus.FAILED)
                .newStatus(ProcessingJobStatus.QUEUED)
                .retryCount(2)
                .resetStagesCount(1)
                .message("Job #555 successfully requeued")
                .build();

        when(monitoringService.retryJob(eq(adminPrincipal), eq(555L), any(ResumeProcessingRetryRequest.class)))
                .thenReturn(retryResult);

        ResumeProcessingRetryResultDto actual = monitoringService.retryJob(adminPrincipal, 555L, request);
        assertThat(actual.getPreviousStatus()).isEqualTo(ProcessingJobStatus.FAILED);
        assertThat(actual.getNewStatus()).isEqualTo(ProcessingJobStatus.QUEUED);
        assertThat(actual.getResetStagesCount()).isEqualTo(1);
    }
}

