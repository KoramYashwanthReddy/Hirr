package com.hyrrapp.modules.recommendation.experiment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.dto.*;
import com.hyrrapp.modules.recommendation.experiment.entity.*;
import com.hyrrapp.modules.recommendation.experiment.model.*;
import com.hyrrapp.modules.recommendation.experiment.repository.*;
import com.hyrrapp.modules.recommendation.experiment.service.impl.RecommendationExperimentServiceImpl;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationExperimentServiceTest {

    @Mock
    private RecommendationExperimentRepository experimentRepository;

    @Mock
    private ExperimentVariantRepository variantRepository;

    @Mock
    private ExperimentAssignmentRepository assignmentRepository;

    @Mock
    private ExperimentExposureRepository exposureRepository;

    @Mock
    private ExperimentAuditLogRepository auditLogRepository;

    @Mock
    private RecommendationActivityRepository activityRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private CacheService cacheService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private RecommendationExperimentServiceImpl experimentService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal recruiterPrincipal;
    private RecommendationExperiment mockExperiment;
    private ExperimentVariant controlVariant;
    private ExperimentVariant treatmentVariant;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("recruiter@acme.com")
                .role(Role.COMPANY_ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();

        mockExperiment = RecommendationExperiment.builder()
                .id(10L)
                .experimentKey("EXP-TEST-001")
                .name("Job Recommendation Freshness Weight Test")
                .category(RecommendationCategory.JOBS)
                .status(ExperimentStatus.DRAFT)
                .unitType(ExperimentalUnitType.USER)
                .primaryMetric(ExperimentMetricType.CLICK_THROUGH_RATE)
                .minSampleSize(50)
                .confidenceThreshold(0.95)
                .p95LatencyThresholdMs(150.0)
                .maxErrorRateThreshold(0.05)
                .maxDismissalRateThreshold(0.20)
                .configurationVersion(1)
                .variants(new ArrayList<>())
                .build();

        controlVariant = ExperimentVariant.builder()
                .id(101L)
                .experiment(mockExperiment)
                .variantKey("CONTROL")
                .name("Control (Baseline Weights)")
                .isControl(true)
                .trafficAllocation(50.0)
                .rankingStrategy("BALANCED")
                .freshnessWeight(0.15)
                .preferenceWeight(0.20)
                .active(true)
                .build();

        treatmentVariant = ExperimentVariant.builder()
                .id(102L)
                .experiment(mockExperiment)
                .variantKey("VARIANT_A")
                .name("Treatment A (Freshness Boost)")
                .isControl(false)
                .trafficAllocation(50.0)
                .rankingStrategy("FRESHNESS_FIRST")
                .freshnessWeight(0.35)
                .preferenceWeight(0.15)
                .active(true)
                .build();

        mockExperiment.getVariants().add(controlVariant);
        mockExperiment.getVariants().add(treatmentVariant);
    }

    @Test
    @DisplayName("Create experiment successfully in DRAFT status with valid variants")
    void createExperiment_success() {
        ExperimentCreateRequest request = ExperimentCreateRequest.builder()
                .experimentKey("EXP-JOBS-WEIGHTS")
                .name("Test Job Weights")
                .category(RecommendationCategory.JOBS)
                .primaryMetric(ExperimentMetricType.CLICK_THROUGH_RATE)
                .variants(List.of(
                        ExperimentVariantDto.builder().variantKey("CONTROL").name("Control").isControl(true).trafficAllocation(50.0).build(),
                        ExperimentVariantDto.builder().variantKey("VARIANT_A").name("Variant A").isControl(false).trafficAllocation(50.0).build()
                ))
                .build();

        when(experimentRepository.existsByExperimentKey("EXP-JOBS-WEIGHTS")).thenReturn(false);
        when(experimentRepository.save(any(RecommendationExperiment.class))).thenAnswer(invocation -> {
            RecommendationExperiment saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        ExperimentDto result = experimentService.createExperiment(adminPrincipal, request);

        assertNotNull(result);
        assertEquals("EXP-JOBS-WEIGHTS", result.getExperimentKey());
        assertEquals(ExperimentStatus.DRAFT, result.getStatus());
        verify(variantRepository).saveAll(anyList());
        verify(auditLogRepository).save(any(ExperimentAuditLog.class));
        verify(cacheInvalidationService).invalidateExperiment(1L);
    }

    @Test
    @DisplayName("Create experiment rejects invalid traffic allocation not summing to 100%")
    void createExperiment_invalidTraffic_throwsException() {
        ExperimentCreateRequest request = ExperimentCreateRequest.builder()
                .experimentKey("EXP-INVALID-ALLOC")
                .name("Invalid Allocation")
                .variants(List.of(
                        ExperimentVariantDto.builder().variantKey("CONTROL").name("Control").isControl(true).trafficAllocation(40.0).build(),
                        ExperimentVariantDto.builder().variantKey("VARIANT_A").name("Variant A").isControl(false).trafficAllocation(50.0).build()
                ))
                .build();

        when(experimentRepository.existsByExperimentKey("EXP-INVALID-ALLOC")).thenReturn(false);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> experimentService.createExperiment(adminPrincipal, request));

        assertTrue(ex.getMessage().contains("must equal exactly 100.0%"));
    }

    @Test
    @DisplayName("Create experiment rejects when no control variant is specified")
    void createExperiment_noControl_throwsException() {
        ExperimentCreateRequest request = ExperimentCreateRequest.builder()
                .experimentKey("EXP-NO-CONTROL")
                .name("No Control")
                .variants(List.of(
                        ExperimentVariantDto.builder().variantKey("VARIANT_A").name("Variant A").isControl(false).trafficAllocation(50.0).build(),
                        ExperimentVariantDto.builder().variantKey("VARIANT_B").name("Variant B").isControl(false).trafficAllocation(50.0).build()
                ))
                .build();

        when(experimentRepository.existsByExperimentKey("EXP-NO-CONTROL")).thenReturn(false);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> experimentService.createExperiment(adminPrincipal, request));

        assertTrue(ex.getMessage().contains("must specify exactly ONE control variant"));
    }

    @Test
    @DisplayName("Lifecycle transition: PREPARE then ACTIVATE then PAUSE then RESUME")
    void transitionLifecycle_fullCycle() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(mockExperiment));
        when(experimentRepository.save(any(RecommendationExperiment.class))).thenAnswer(i -> i.getArgument(0));

        // 1. PREPARE: DRAFT -> READY
        ExperimentTransitionRequest prepRequest = ExperimentTransitionRequest.builder()
                .action(ExperimentLifecycleAction.PREPARE)
                .build();
        ExperimentDto readyResult = experimentService.transitionLifecycle(adminPrincipal, 10L, prepRequest);
        assertEquals(ExperimentStatus.READY, readyResult.getStatus());

        // 2. ACTIVATE: READY -> RUNNING
        when(experimentRepository.findActiveExperimentsForEvaluation(eq(ExperimentStatus.RUNNING), any(), any()))
                .thenReturn(Collections.emptyList());

        ExperimentTransitionRequest activateRequest = ExperimentTransitionRequest.builder()
                .action(ExperimentLifecycleAction.ACTIVATE)
                .build();
        ExperimentDto runningResult = experimentService.transitionLifecycle(adminPrincipal, 10L, activateRequest);
        assertEquals(ExperimentStatus.RUNNING, runningResult.getStatus());
        assertNotNull(mockExperiment.getStartDate());

        // 3. PAUSE: RUNNING -> PAUSED
        ExperimentTransitionRequest pauseRequest = ExperimentTransitionRequest.builder()
                .action(ExperimentLifecycleAction.PAUSE)
                .build();
        ExperimentDto pausedResult = experimentService.transitionLifecycle(adminPrincipal, 10L, pauseRequest);
        assertEquals(ExperimentStatus.PAUSED, pausedResult.getStatus());

        // 4. RESUME: PAUSED -> RUNNING
        ExperimentTransitionRequest resumeRequest = ExperimentTransitionRequest.builder()
                .action(ExperimentLifecycleAction.RESUME)
                .build();
        ExperimentDto resumedResult = experimentService.transitionLifecycle(adminPrincipal, 10L, resumeRequest);
        assertEquals(ExperimentStatus.RUNNING, resumedResult.getStatus());
    }

    @Test
    @DisplayName("Activation rejected when conflicting experiment is already running for the same category")
    void transitionLifecycle_conflictingActiveExperiment_throwsException() {
        mockExperiment.setStatus(ExperimentStatus.READY);

        RecommendationExperiment conflicting = RecommendationExperiment.builder()
                .id(99L)
                .experimentKey("EXP-ALREADY-RUNNING")
                .category(RecommendationCategory.JOBS)
                .status(ExperimentStatus.RUNNING)
                .build();

        when(experimentRepository.findById(10L)).thenReturn(Optional.of(mockExperiment));
        when(experimentRepository.findActiveExperimentsForEvaluation(eq(ExperimentStatus.RUNNING), any(), any()))
                .thenReturn(List.of(conflicting));

        ExperimentTransitionRequest activateRequest = ExperimentTransitionRequest.builder()
                .action(ExperimentLifecycleAction.ACTIVATE)
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> experimentService.transitionLifecycle(adminPrincipal, 10L, activateRequest));

        assertTrue(ex.getMessage().contains("Conflicting experiment"));
    }

    @Test
    @DisplayName("Deterministic assignment is stable across calls for the same user")
    void resolveAssignment_deterministicAndStable() {
        mockExperiment.setStatus(ExperimentStatus.RUNNING);

        when(experimentRepository.findById(10L)).thenReturn(Optional.of(mockExperiment));
        when(variantRepository.findByExperimentIdAndActiveTrue(10L)).thenReturn(List.of(controlVariant, treatmentVariant));
        when(assignmentRepository.findByExperimentIdAndUnitId(eq(10L), eq("USER:42"))).thenReturn(Optional.empty());

        when(assignmentRepository.save(any(ExperimentAssignment.class))).thenAnswer(i -> {
            ExperimentAssignment saved = i.getArgument(0);
            saved.setId(1001L);
            return saved;
        });

        ExperimentAssignmentDto firstAssignment = experimentService.resolveAssignment(10L, ExperimentalUnitType.USER, "USER:42");
        assertNotNull(firstAssignment);
        assertNotNull(firstAssignment.getVariantKey());

        // Subsequent lookup returns cached/existing assignment
        when(cacheService.get(any(), eq(ExperimentAssignmentDto.class))).thenReturn(Optional.of(firstAssignment));

        ExperimentAssignmentDto secondAssignment = experimentService.resolveAssignment(10L, ExperimentalUnitType.USER, "USER:42");
        assertEquals(firstAssignment.getVariantKey(), secondAssignment.getVariantKey());
        assertEquals(firstAssignment.getVariantId(), secondAssignment.getVariantId());
    }

    @Test
    @DisplayName("Emergency rollback cancels running experiment, sets audit reason, and invalidates cache")
    void rollbackExperiment_success() {
        mockExperiment.setStatus(ExperimentStatus.RUNNING);
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(mockExperiment));
        when(experimentRepository.save(any(RecommendationExperiment.class))).thenAnswer(i -> i.getArgument(0));

        ExperimentRollbackRequest request = ExperimentRollbackRequest.builder()
                .reason("P95 latency spike detected in recommendation pipeline")
                .details("Automated latency monitor detected 220ms P95 latency breach")
                .build();

        ExperimentDto result = experimentService.rollbackExperiment(adminPrincipal, 10L, request);

        assertEquals(ExperimentStatus.CANCELLED, result.getStatus());
        assertNotNull(mockExperiment.getEndDate());
        verify(auditLogRepository).save(argThat(log ->
                log.getAction().equals("ROLLBACK") &&
                log.getReason().contains("P95 latency spike")
        ));
        verify(cacheInvalidationService).invalidateExperiment(10L);
    }

    @Test
    @DisplayName("Evaluate experiment computes two-proportion z-test, relative lift, and guardrail metrics")
    void evaluateExperiment_statisticalCalculations() {
        mockExperiment.setStatus(ExperimentStatus.RUNNING);
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(mockExperiment));
        when(variantRepository.findByExperimentId(10L)).thenReturn(List.of(controlVariant, treatmentVariant));

        when(exposureRepository.countByExperimentIdAndVariantId(10L, 101L)).thenReturn(500L);
        when(exposureRepository.countDistinctUnitsByExperimentIdAndVariantId(10L, 101L)).thenReturn(500L);

        when(exposureRepository.countByExperimentIdAndVariantId(10L, 102L)).thenReturn(500L);
        when(exposureRepository.countDistinctUnitsByExperimentIdAndVariantId(10L, 102L)).thenReturn(500L);

        when(activityRepository.countByCategoryAndActivityTypeInAndCreatedAtBetween(any(), any(), any(), any())).thenReturn(100L);

        ExperimentEvaluationDto evaluation = experimentService.evaluateExperiment(adminPrincipal, 10L);

        assertNotNull(evaluation);
        assertEquals(10L, evaluation.getExperimentId());
        assertEquals(2, evaluation.getVariantPerformances().size());

        VariantPerformanceDto treatmentPerf = evaluation.getVariantPerformances().stream()
                .filter(v -> "VARIANT_A".equals(v.getVariantKey()))
                .findFirst()
                .orElseThrow();

        assertNotNull(treatmentPerf.getZScore());
        assertNotNull(treatmentPerf.getPValue());
        assertNotNull(treatmentPerf.getConfidenceIntervalLower());
        assertNotNull(treatmentPerf.getConfidenceIntervalUpper());
        assertTrue(treatmentPerf.getSampleSufficiencyMet());

        assertNotNull(evaluation.getGuardrailReport());
        assertTrue(evaluation.getGuardrailReport().getAllGuardrailsPassed());
    }

    @Test
    @DisplayName("Ranking context enrichment applies variant weights when experiment is running")
    void enrichRankingContextWithExperiment_appliesVariantOverrides() {
        mockExperiment.setStatus(ExperimentStatus.RUNNING);

        when(experimentRepository.findActiveExperimentsForEvaluation(eq(ExperimentStatus.RUNNING), eq(RecommendationCategory.JOBS), any()))
                .thenReturn(List.of(mockExperiment));

        ExperimentAssignmentDto mockAsgn = ExperimentAssignmentDto.builder()
                .experimentId(10L)
                .variantId(102L)
                .variantKey("VARIANT_A")
                .freshnessWeight(0.35)
                .preferenceWeight(0.15)
                .minScoreThreshold(10.0)
                .rankingStrategy("FRESHNESS_FIRST")
                .build();

        when(cacheService.get(any(), eq(ExperimentAssignmentDto.class))).thenReturn(Optional.of(mockAsgn));

        RankingContext context = RankingContext.builder()
                .freshnessWeight(0.15)
                .preferenceWeight(0.20)
                .minScoreThreshold(0.0)
                .build();

        RankingContext enriched = experimentService.enrichRankingContextWithExperiment(context, RecommendationCategory.JOBS, null, 42L);

        assertNotNull(enriched);
        assertEquals(10L, enriched.getExperimentId());
        assertEquals(102L, enriched.getVariantId());
        assertEquals("VARIANT_A", enriched.getVariantKey());
        assertEquals(0.35, enriched.getFreshnessWeight());
        assertEquals(0.15, enriched.getPreferenceWeight());
        assertEquals(10.0, enriched.getMinScoreThreshold());
        assertEquals("FRESHNESS_FIRST", enriched.getRankingStrategyOverride());
    }

    @Test
    @DisplayName("Unauthorized user cannot create or manage experiments across companies")
    void security_crossCompanyAccessDenied() {
        ExperimentCreateRequest request = ExperimentCreateRequest.builder()
                .experimentKey("EXP-UNAUTH")
                .name("Unauthorized Company Experiment")
                .companyId(999L) // Recruiter belongs to company 100, not 999
                .variants(List.of(
                        ExperimentVariantDto.builder().variantKey("CONTROL").name("C").isControl(true).trafficAllocation(50.0).build(),
                        ExperimentVariantDto.builder().variantKey("V1").name("V").isControl(false).trafficAllocation(50.0).build()
                ))
                .build();

        doThrow(new AccessDeniedException("Access denied to company 999"))
                .when(securityValidator).assertCompanyTenantAccess(eq(recruiterPrincipal), eq(999L));

        assertThrows(AccessDeniedException.class, () ->
                experimentService.createExperiment(recruiterPrincipal, request)
        );
    }
}
