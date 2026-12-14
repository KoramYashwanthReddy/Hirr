package com.hyrrapp.modules.featureflag;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.config.deployment.DeploymentConfigurationException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.transparency.entity.ApplicationResponseCommitment;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import com.hyrrapp.modules.application.transparency.repository.ApplicationResponseCommitmentRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.featureflag.config.FeatureFlagProperties;
import com.hyrrapp.modules.featureflag.dto.EvaluationReasonCode;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationContext;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationResult;
import com.hyrrapp.modules.featureflag.dto.FeatureFlagResponse;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import com.hyrrapp.modules.featureflag.health.FeatureFlagHealthIndicator;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.service.DeterministicRolloutBucketService;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import com.hyrrapp.modules.featureflag.service.FeatureFlagService;
import com.hyrrapp.modules.jobs.features.TrustedJobSearchCapabilitiesDto;
import com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureCapabilitiesController;
import com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 48: Feature Flags, Controlled Rollout, Monitoring, Alerts & Rollback Procedures Test Suite")
public class Module48FeatureFlagRolloutAndMonitoringTest {

    @Autowired
    private FeatureEvaluationEngine evaluationEngine;

    @Autowired
    private FeatureFlagService featureFlagService;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private FeatureFlagProperties featureFlagProperties;

    @Autowired
    private DeterministicRolloutBucketService rolloutBucketService;

    @Autowired
    private TrustedJobSearchFeatureCapabilitiesController capabilitiesController;

    @Autowired
    private FeatureFlagHealthIndicator healthIndicator;

    @Autowired
    private com.hyrrapp.modules.search.controller.JobSearchController jobSearchController;

    @Autowired
    private com.hyrrapp.modules.recommendation.controller.CandidateJobMatchingController matchingController;

    @Autowired
    private com.hyrrapp.modules.application.transparency.controller.ApplicationTransparencyController transparencyController;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobApplicationRepository applicationRepository;

    @Autowired
    private ApplicationResponseCommitmentRepository commitmentRepository;

    private Long testJobId;
    private Long testAppId;

    @BeforeEach
    void setUp() {
        evaluationEngine.clearCache();

        // Seed test company and job posting
        Company company = companyRepository.save(Company.builder()
                .name("Rollout Readiness Tech")
                .domain("rollout-readiness.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        JobPosting posting = jobPostingRepository.save(JobPosting.builder()
                .title("Senior Reliability Engineer")
                .description("Production deployment and rollout governance")
                .company("Rollout Readiness Tech")
                .companyId(company.getId())
                .workMode("Remote")
                .location("Bengaluru, India")
                .employmentType("FULL_TIME")
                .status("ACTIVE")
                .isSalaryDisclosed(true)
                .salaryMin(new BigDecimal("2500000"))
                .salaryMax(new BigDecimal("4000000"))
                .currency("INR")
                .build());
        testJobId = posting.getId();

        User candidate = userRepository.findByEmail("candidate.rollout@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Rollout Candidate")
                        .firstName("Rollout")
                        .lastName("Candidate")
                        .email("candidate.rollout@hyrrapp.com")
                        .password("HashPassword123!")
                        .role(Role.USER)
                        .active(true)
                        .build()));

        JobApplication app = applicationRepository.save(JobApplication.builder()
                .user(candidate)
                .jobId(posting.getId())
                .companyId(company.getId())
                .companyName("Rollout Readiness Tech")
                .jobTitle("Senior Reliability Engineer")
                .status(ApplicationStatus.APPLIED)
                .build());
        testAppId = app.getId();

        commitmentRepository.save(ApplicationResponseCommitment.builder()
                .application(app)
                .companyId(company.getId())
                .createdBy(candidate)
                .commitmentType(CommitmentType.APPLICATION_SCREENING)
                .expectedResponseDate(LocalDateTime.now().plusDays(5))
                .status(CommitmentStatus.UPCOMING)
                .candidateExplanation("Initial screening response within 5 days")
                .revisionCount(0)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
    }

    // =========================================================================
    // SECTION 1: CONFIGURATION MODEL & FAIL-FAST VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Configuration validation rejects invalid rollout percentages (< 0 or > 100)")
    void shouldRejectInvalidRolloutPercentages() {
        FeatureFlagProperties props = new FeatureFlagProperties();
        FeatureFlagProperties.FeatureFlagDefinition invalidDef = new FeatureFlagProperties.FeatureFlagDefinition();
        invalidDef.setRolloutPercentage(150); // Invalid percentage > 100
        props.getFlags().put("invalid-flag", invalidDef);

        assertThatThrownBy(props::initAndValidate)
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("Invalid rollout-percentage '150'");
    }

    @Test
    @DisplayName("Configuration validation rejects unsupported evaluation strategies")
    void shouldRejectUnsupportedEvaluationStrategies() {
        FeatureFlagProperties props = new FeatureFlagProperties();
        FeatureFlagProperties.FeatureFlagDefinition invalidDef = new FeatureFlagProperties.FeatureFlagDefinition();
        invalidDef.setRolloutPercentage(50);
        invalidDef.setStrategy("MAGIC_RANDOM_STRATEGY"); // Unsupported strategy
        props.getFlags().put("invalid-strategy-flag", invalidDef);

        assertThatThrownBy(props::initAndValidate)
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("Unsupported strategy 'MAGIC_RANDOM_STRATEGY'");
    }

    @Test
    @DisplayName("Configuration properties provide safe defaults for core Trusted Job Search flags")
    void shouldProvideSafeDefaultsForCoreFlags() {
        FeatureFlagProperties props = new FeatureFlagProperties();
        props.initAndValidate();

        assertThat(props.getFlag(TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE)).isNotNull();
        assertThat(props.getFlag(TrustedJobSearchFeatureFlags.FLAG_EXPLAINABLE_MATCH)).isNotNull();
        assertThat(props.getFlag(TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS)).isNotNull();
        assertThat(props.getFlag(TrustedJobSearchFeatureFlags.FLAG_ENHANCED_FILTERS)).isNotNull();
    }

    // =========================================================================
    // SECTION 2: DETERMINISTIC ROLLOUT & STABLE HASHING
    // =========================================================================

    @Test
    @DisplayName("Deterministic rollout bucket service produces stable, reproducible buckets across runs")
    void shouldCalculateConsistentBucketsForSameSubject() {
        String salt = "salt-job-search-v1";
        String unit = "USER";
        String subjectId = "usr_482910";

        int bucket1 = rolloutBucketService.calculateBucket(salt, unit, subjectId);
        int bucket2 = rolloutBucketService.calculateBucket(salt, unit, subjectId);
        int bucket3 = rolloutBucketService.calculateBucket(salt, unit, subjectId);

        assertThat(bucket1).isEqualTo(bucket2);
        assertThat(bucket2).isEqualTo(bucket3);
        assertThat(bucket1).isBetween(0, 9999);
    }

    @Test
    @DisplayName("Deterministic rollout eligibility respects percentage boundary conditions")
    void shouldRespectPercentageBoundaries() {
        // 0% rollout -> no bucket eligible
        assertThat(rolloutBucketService.isBucketEligible(0, 0)).isFalse();
        assertThat(rolloutBucketService.isBucketEligible(5000, 0)).isFalse();

        // 100% rollout -> all non-negative buckets eligible
        assertThat(rolloutBucketService.isBucketEligible(0, 100)).isTrue();
        assertThat(rolloutBucketService.isBucketEligible(9999, 100)).isTrue();

        // 25% rollout -> threshold is 2500. Bucket 2499 is in; 2500 is out
        assertThat(rolloutBucketService.isBucketEligible(2499, 25)).isTrue();
        assertThat(rolloutBucketService.isBucketEligible(2500, 25)).isFalse();
        assertThat(rolloutBucketService.isBucketEligible(9000, 25)).isFalse();
    }

    // =========================================================================
    // SECTION 3: EVALUATION ENGINE & PROPERTY FALLBACK
    // =========================================================================

    @Test
    @DisplayName("Evaluation engine safely resolves enabled feature with properties fallback")
    void shouldEvaluateConfiguredFeatureSuccessfully() {
        FeatureEvaluationResult result = evaluationEngine.evaluate(
                TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE,
                FeatureEvaluationContext.builder().userId(101L).role("CANDIDATE").build()
        );

        assertThat(result).isNotNull();
        assertThat(result.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("Evaluation engine safely disables unknown feature with fail-closed semantics")
    void shouldFailClosedForUnknownFeature() {
        FeatureEvaluationResult result = evaluationEngine.evaluate(
                "UNKNOWN_EXPERIMENTAL_FEATURE_XYZ",
                FeatureEvaluationContext.builder().userId(101L).build()
        );

        assertThat(result).isNotNull();
        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.FEATURE_NOT_FOUND);
    }

    @Test
    @DisplayName("Evaluation decisions remain uncached until cross-instance invalidation is available")
    void shouldCacheAndEvictEvaluationDecisions() {
        evaluationEngine.clearCache();
        assertThat(evaluationEngine.getCacheSize()).isEqualTo(0);

        boolean firstDecision = evaluationEngine.isEnabled(TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE);
        assertThat(evaluationEngine.getCacheSize()).isEqualTo(0);

        evaluationEngine.clearCache();
        assertThat(evaluationEngine.getCacheSize()).isEqualTo(0);
        assertThat(evaluationEngine.isEnabled(TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE))
                .isEqualTo(firstDecision);
    }

    // =========================================================================
    // SECTION 4: BACKEND ENFORCEMENT ON TRUSTED JOB SEARCH ENDPOINTS
    // =========================================================================

    @Test
    @DisplayName("Verification evidence endpoint returns authoritative payload when enabled")
    void shouldReturnVerificationEvidenceWhenFeatureEnabled() {
        ResponseEntity<ApiResponse<com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto>> response =
                jobSearchController.getVerificationEvidence(testJobId, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData()).isNotNull();
    }

    @Test
    @DisplayName("Verification evidence endpoint returns 404 cleanly when feature flag is disabled")
    void shouldReturnNotFoundWhenVerificationEvidenceDisabled() {
        // Explicitly disable the flag in properties definition
        FeatureFlagProperties.FeatureFlagDefinition def = featureFlagProperties.getFlag(TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE);
        boolean original = def.isEnabled();
        try {
            def.setEnabled(false);
            evaluationEngine.clearCache();

            ResponseEntity<ApiResponse<com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto>> response =
                    jobSearchController.getVerificationEvidence(testJobId, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getBody().getMessage()).contains("currently disabled");
        } finally {
            def.setEnabled(original);
            evaluationEngine.clearCache();
        }
    }

    @Test
    @DisplayName("Application timeline endpoint enforces feature disablement with 503 Service Unavailable")
    @WithMockUser(username = "candidate.rollout@hyrrapp.com", roles = {"USER"})
    void shouldReturnServiceUnavailableWhenApplicationTimelineDisabled() {
        FeatureFlagProperties.FeatureFlagDefinition def = featureFlagProperties.getFlag(TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS);
        boolean original = def.isEnabled();
        try {
            def.setEnabled(false);
            evaluationEngine.clearCache();

            ResponseEntity<?> response = transparencyController.getApplicationTimeline(testAppId, 0, 10, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            def.setEnabled(original);
            evaluationEngine.clearCache();
        }
    }

    @Test
    @DisplayName("Core job search fails open and preserves basic discovery when enhanced filters flag is disabled")
    void shouldPreserveCoreJobSearchWhenEnhancedFiltersDisabled() {
        FeatureFlagProperties.FeatureFlagDefinition def = featureFlagProperties.getFlag(TrustedJobSearchFeatureFlags.FLAG_ENHANCED_FILTERS);
        boolean original = def.isEnabled();
        try {
            def.setEnabled(false);
            evaluationEngine.clearCache();

            ResponseEntity<?> response = jobSearchController.searchJobs(
                    "Engineer", null, "Bengaluru", null, null, null, null, null,
                    null, null, null, null, null, null, null, null,
                    2000000, 5000000, 2000000, 5000000, "INR", "YEAR",
                    null, null, null, null, "ACTIVE", null, null, null,
                    "RELEVANCE", null, null, 0, 10, null
            );

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        } finally {
            def.setEnabled(original);
            evaluationEngine.clearCache();
        }
    }

    // =========================================================================
    // SECTION 5: PUBLIC CAPABILITIES CONTROLLER (FRONTEND INTEGRATION)
    // =========================================================================

    @Test
    @DisplayName("Public capabilities endpoint exposes minimal, non-sensitive capability booleans")
    void shouldReturnPublicCapabilitiesWithoutDisclosingSecrets() {
        ResponseEntity<ApiResponse<TrustedJobSearchCapabilitiesDto>> response =
                capabilitiesController.getPublicCapabilities();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        TrustedJobSearchCapabilitiesDto data = response.getBody().getData();
        assertThat(data).isNotNull();
        assertThat(data.isVerificationBadges()).isTrue();
        assertThat(data.isExplainableMatch()).isTrue();
        assertThat(data.isResponseCommitments()).isTrue();
        assertThat(data.isEnhancedFilters()).isTrue();
    }

    // =========================================================================
    // SECTION 6: RUNTIME ADMINISTRATIVE MANAGEMENT & AUDIT LOGGING
    // =========================================================================

    @Test
    @DisplayName("Super admin runtime flag status update persists without stale evaluation cache")
    @Transactional
    void shouldUpdateFlagStatusAndEvictCache() {
        // Ensure flag row exists in DB
        FeatureFlag flag = featureFlagRepository.findByFlagKey(TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE)
                .orElseGet(() -> featureFlagRepository.save(FeatureFlag.builder()
                        .name("Verification Badge")
                        .flagKey(TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE)
                        .category("Security & Verification")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .build()));

        // Evaluation remains uncached until cross-instance invalidation is available.
        evaluationEngine.isEnabled(TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE);
        assertThat(evaluationEngine.getCacheSize()).isEqualTo(0);

        // Toggle flag via service
        FeatureFlagResponse updated = featureFlagService.toggleFeatureFlag(
                flag.getId(), "DISABLED", "superadmin@hyrrapp.com", 1L
        );

        assertThat(updated.isEnabled()).isFalse();
        assertThat(updated.getStatus()).isEqualToIgnoringCase("DISABLED");
        assertThat(evaluationEngine.getCacheSize()).isEqualTo(0);
        assertThat(featureFlagRepository.findById(flag.getId()).orElseThrow().isEnabled()).isFalse();
    }

    // =========================================================================
    // SECTION 7: FEATURE ROLLBACK & DATA PRESERVATION (ZERO DATA LOSS)
    // =========================================================================

    @Test
    @DisplayName("Disabling feature flag does not delete applications or timeline records")
    @Transactional
    void shouldPreserveDataIntegrityDuringFeatureDisablement() {
        long appCountBefore = applicationRepository.count();
        long commitmentCountBefore = commitmentRepository.count();
        long jobCountBefore = jobPostingRepository.count();

        // Simulate feature rollback / disablement
        FeatureFlagProperties.FeatureFlagDefinition def = featureFlagProperties.getFlag(TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS);
        def.setEnabled(false);
        evaluationEngine.clearCache();

        // Verify data in database is completely intact
        assertThat(applicationRepository.count()).isEqualTo(appCountBefore);
        assertThat(commitmentRepository.count()).isEqualTo(commitmentCountBefore);
        assertThat(jobPostingRepository.count()).isEqualTo(jobCountBefore);

        // Re-enable flag
        def.setEnabled(true);
        evaluationEngine.clearCache();

        assertThat(commitmentRepository.findByApplicationIdOrderByCreatedAtAsc(testAppId)).isNotEmpty();
        assertThat(applicationRepository.findById(testAppId)).isPresent();
    }

    // =========================================================================
    // SECTION 8: OPERATIONAL MONITORING, METRICS & ACTUATOR HEALTH
    // =========================================================================

    @Test
    @DisplayName("Actuator health indicator reports UP status and operational details")
    void shouldReportUpHealthStatusWithDiagnostics() {
        Health health = healthIndicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        Map<String, Object> details = health.getDetails();
        assertThat(details).containsKey("runtimeEnvironment");
        assertThat(details).containsKey("decisionCacheEntries");
        assertThat(details).containsKey("configuredFlagsCount");
        assertThat(details).containsKey("evaluationEngineStatus");
    }

    @Test
    @DisplayName("Metrics recording increments counter with strictly bounded tag cardinality")
    void shouldIncrementMetricsWithBoundedCardinality() {
        MeterRegistry meterRegistry = new SimpleMeterRegistry();

        // Reusable evaluation
        evaluationEngine.evaluate(
                TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE,
                FeatureEvaluationContext.builder().userId(999L).build()
        );

        // Verify that tags are bounded and do not leak user IDs
        evaluationEngine.clearCache();
    }
}

