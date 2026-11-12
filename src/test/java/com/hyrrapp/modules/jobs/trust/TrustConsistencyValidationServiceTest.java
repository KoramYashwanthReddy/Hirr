package com.hyrrapp.modules.jobs.trust;

import com.hyrrapp.modules.jobs.entity.IndividualPosterVerification;
import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import com.hyrrapp.modules.jobs.quality.JobCompletenessStatus;
import com.hyrrapp.modules.jobs.quality.JobFreshnessStatus;
import com.hyrrapp.modules.jobs.quality.JobInformationQualityDto;
import com.hyrrapp.modules.jobs.quality.JobQualityEvaluationService;
import com.hyrrapp.modules.jobs.repository.IndividualPosterVerificationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 15 — Trust Signal Consistency, Provenance & End-to-End Verification Unit Tests")
class TrustConsistencyValidationServiceTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private IndividualPosterVerificationRepository posterVerificationRepository;

    @Mock
    private ObjectProvider<JobQualityEvaluationService> qualityServiceProvider;

    @Mock
    private JobQualityEvaluationService qualityEvaluationService;

    private TrustConsistencyValidationServiceImpl service;

    private final Instant fixedInstant = Instant.parse("2026-11-12T00:00:00Z");
    private final Clock fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC);
    private final LocalDateTime now = LocalDateTime.ofInstant(fixedInstant, ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        lenient().when(qualityServiceProvider.getIfAvailable()).thenReturn(qualityEvaluationService);
        service = new TrustConsistencyValidationServiceImpl(
                companyRepository,
                posterVerificationRepository,
                qualityServiceProvider
        );
    }

    @Nested
    @DisplayName("1. Company Trust Reconciliation")
    class CompanyTrustTests {

        @Test
        @DisplayName("Verified company with matching job status yields consistent company trust and valid provenance")
        void testVerifiedCompany_Consistent() {
            Company company = Company.builder()
                    .id(101L)
                    .name("Stripe Technologies")
                    .verification("VERIFIED")
                    .verificationStatus("VERIFIED")
                    .createdAt(now.minusMonths(2))
                    .updatedAt(now.minusDays(5))
                    .build();

            when(companyRepository.findById(101L)).thenReturn(Optional.of(company));

            JobPosting job = JobPosting.builder()
                    .id(1L)
                    .companyId(101L)
                    .company("Stripe Technologies")
                    .isCompanyVerified(true)
                    .status("ACTIVE")
                    .createdAt(now.minusDays(5))
                    .publishedAt(now.minusDays(5))
                    .build();

            JobTrustAssessmentDto assessment = service.evaluateTrustConsistency(job, fixedClock);

            assertThat(assessment.getCompanyStatus()).isEqualTo("VERIFIED");
            assertThat(assessment.getConsistencyStatus()).isEqualTo("CONSISTENT");
            assertThat(assessment.getReasonCodes()).contains(TrustReasonCode.COMPANY_VERIFIED_BY_AUTHORITY);
            assertThat(assessment.getProvenanceRecords()).anyMatch(p ->
                    "COMPANY_VERIFICATION".equals(p.getSignalName()) && Boolean.TRUE.equals(p.getIsCurrentValid()));
        }

        @Test
        @DisplayName("Company status mismatch (Job claims verified, but company is unverified) produces CONFLICTING status")
        void testCompanyStatusMismatch_Conflict() {
            Company unverifiedCompany = Company.builder()
                    .id(102L)
                    .name("Unv Corp")
                    .verification("UNVERIFIED")
                    .verificationStatus("UNVERIFIED")
                    .build();

            when(companyRepository.findById(102L)).thenReturn(Optional.of(unverifiedCompany));

            JobPosting job = JobPosting.builder()
                    .id(2L)
                    .companyId(102L)
                    .isCompanyVerified(true) // Fraudulent or drifted claim!
                    .status("ACTIVE")
                    .build();

            JobTrustAssessmentDto assessment = service.evaluateTrustConsistency(job, fixedClock);

            assertThat(assessment.getCompanyStatus()).isEqualTo("UNVERIFIED");
            assertThat(assessment.getConsistencyStatus()).isEqualTo("CONFLICTING");
            assertThat(assessment.getOverallAssessment()).isEqualTo(TrustReasonCode.CONFLICTING_EVIDENCE);
            assertThat(assessment.getReasonCodes()).contains(TrustReasonCode.COMPANY_STATUS_MISMATCH);
        }
    }

    @Nested
    @DisplayName("2. Recruiter / Publisher Trust Reconciliation")
    class PublisherTrustTests {

        @Test
        @DisplayName("Authorized publisher with valid non-expired verification yields AUTHORIZED status")
        void testAuthorizedPublisher() {
            IndividualPosterVerification pv = IndividualPosterVerification.builder()
                    .id(201L)
                    .userId(501L)
                    .status(PosterVerificationStatus.VERIFIED)
                    .verifiedAt(now.minusDays(10))
                    .expiresAt(now.plusDays(80))
                    .build();

            when(posterVerificationRepository.findByUserId(501L)).thenReturn(Optional.of(pv));

            JobPosting job = JobPosting.builder()
                    .id(3L)
                    .userId(501L)
                    .status("ACTIVE")
                    .build();

            JobTrustAssessmentDto assessment = service.evaluateTrustConsistency(job, fixedClock);

            assertThat(assessment.getPublisherStatus()).isEqualTo("AUTHORIZED");
            assertThat(assessment.getReasonCodes()).contains(TrustReasonCode.PUBLISHER_AUTHORIZED);
            assertThat(assessment.getProvenanceRecords()).anyMatch(p ->
                    "PUBLISHER_AUTHORIZATION".equals(p.getSignalName()) && Boolean.TRUE.equals(p.getIsCurrentValid()));
        }

        @Test
        @DisplayName("Revoked publisher membership produces REVOKED status and CONFLICTING assessment")
        void testRevokedPublisher_Conflict() {
            IndividualPosterVerification pv = IndividualPosterVerification.builder()
                    .id(202L)
                    .userId(502L)
                    .status(PosterVerificationStatus.REVOKED)
                    .updatedAt(now.minusDays(1))
                    .build();

            when(posterVerificationRepository.findByUserId(502L)).thenReturn(Optional.of(pv));

            JobPosting job = JobPosting.builder()
                    .id(4L)
                    .userId(502L)
                    .status("ACTIVE")
                    .build();

            JobTrustAssessmentDto assessment = service.evaluateTrustConsistency(job, fixedClock);

            assertThat(assessment.getPublisherStatus()).isEqualTo("REVOKED");
            assertThat(assessment.getConsistencyStatus()).isEqualTo("CONFLICTING");
            assertThat(assessment.getOverallAssessment()).isEqualTo(TrustReasonCode.CONFLICTING_EVIDENCE);
            assertThat(assessment.getReasonCodes()).contains(TrustReasonCode.PUBLISHER_MEMBERSHIP_REVOKED);
        }
    }

    @Nested
    @DisplayName("3. Job Lifecycle & Expiration Reconciliation")
    class LifecycleTests {

        @Test
        @DisplayName("Active job with past expiration date is detected as EXPIRED with LIFECYCLE_MISMATCH")
        void testExpiredJob_Mismatch() {
            JobPosting job = JobPosting.builder()
                    .id(5L)
                    .status("ACTIVE") // Claimed active
                    .expiresAt(now.minusDays(2)) // But actually expired!
                    .build();

            JobTrustAssessmentDto assessment = service.evaluateTrustConsistency(job, fixedClock);

            assertThat(assessment.getJobLifecycleStatus()).isEqualTo("EXPIRED");
            assertThat(assessment.getConsistencyStatus()).isEqualTo("CONFLICTING");
            assertThat(assessment.getReasonCodes()).contains(TrustReasonCode.JOB_EXPIRED, TrustReasonCode.JOB_LIFECYCLE_MISMATCH);
        }

        @Test
        @DisplayName("Closed job correctly reflects CLOSED lifecycle state")
        void testClosedJob() {
            JobPosting job = JobPosting.builder()
                    .id(6L)
                    .status("CLOSED")
                    .build();

            JobTrustAssessmentDto assessment = service.evaluateTrustConsistency(job, fixedClock);

            assertThat(assessment.getJobLifecycleStatus()).isEqualTo("CLOSED");
            assertThat(assessment.getReasonCodes()).contains(TrustReasonCode.REVOKED_OR_CLOSED_EXPOSED);
        }
    }

    @Nested
    @DisplayName("4. Freshness and Completeness Reconciliation (Module 14 Integration)")
    class QualityReconciliationTests {

        @Test
        @DisplayName("Fresh and Complete quality signals are mapped consistently into trust assessment")
        void testQualitySignalsIntegrated() {
            JobPosting job = JobPosting.builder()
                    .id(7L)
                    .status("ACTIVE")
                    .build();

            JobInformationQualityDto quality = JobInformationQualityDto.builder()
                    .jobId(7L)
                    .freshnessStatus(JobFreshnessStatus.FRESH)
                    .completenessStatus(JobCompletenessStatus.COMPLETE)
                    .build();

            when(qualityEvaluationService.evaluateQuality(eq(job), any(Clock.class))).thenReturn(quality);

            JobTrustAssessmentDto assessment = service.evaluateTrustConsistency(job, fixedClock);

            assertThat(assessment.getFreshnessStatus()).isEqualTo("FRESH");
            assertThat(assessment.getCompletenessStatus()).isEqualTo("COMPLETE");
            assertThat(assessment.getReasonCodes()).contains(
                    TrustReasonCode.FRESHNESS_EVIDENCE_CONFIRMED,
                    TrustReasonCode.COMPLETENESS_CONFIRMED
            );
        }
    }

    @Nested
    @DisplayName("5. Uncertainty & Missing Evidence Handling")
    class UncertaintyTests {

        @Test
        @DisplayName("Job with no company or publisher evidence produces LIMITED_EVIDENCE without artificial numeric score")
        void testLimitedEvidence() {
            JobPosting job = JobPosting.builder()
                    .id(8L)
                    .status("ACTIVE")
                    .build();

            JobTrustAssessmentDto assessment = service.evaluateTrustConsistency(job, fixedClock);

            assertThat(assessment.getConsistencyStatus()).isEqualTo("CONSISTENT");
            assertThat(assessment.getOverallAssessment()).isEqualTo(TrustReasonCode.LIMITED_EVIDENCE);
            assertThat(assessment.getCompanyStatus()).isEqualTo("NOT_ASSOCIATED");
            assertThat(assessment.getPublisherStatus()).isEqualTo("NOT_FOUND");
        }

        @Test
        @DisplayName("Null job produces UNABLE_TO_EVALUATE safely without NPE")
        void testNullJob() {
            JobTrustAssessmentDto assessment = service.evaluateTrustConsistency(null, fixedClock);

            assertThat(assessment.getOverallAssessment()).isEqualTo(TrustReasonCode.UNABLE_TO_EVALUATE);
            assertThat(assessment.getConsistencyStatus()).isEqualTo("UNKNOWN");
        }
    }
}

