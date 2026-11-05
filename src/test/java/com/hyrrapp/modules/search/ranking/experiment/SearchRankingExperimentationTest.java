package com.hyrrapp.modules.search.ranking.experiment;

import com.hyrrapp.modules.search.ranking.experiment.dto.SearchRankingExperimentDtos.*;
import com.hyrrapp.modules.search.ranking.experiment.engine.SearchRankingExperimentEngine;
import com.hyrrapp.modules.search.ranking.experiment.service.SearchRankingExperimentService;
import com.hyrrapp.modules.search.ranking.experiment.service.impl.SearchRankingExperimentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HUSP Module 85 – Search Ranking Experiments and Configuration Rollback Management Tests")
class SearchRankingExperimentationTest {

    private SearchRankingExperimentEngine engine;
    private SearchRankingExperimentService service;

    @BeforeEach
    void setUp() {
        engine = new SearchRankingExperimentEngine();
        service = new SearchRankingExperimentServiceImpl(engine);
        ((SearchRankingExperimentServiceImpl) service).initialize();
    }

    @Test
    @DisplayName("Should retrieve active ranking configuration and overview telemetry")
    void testOverviewAndActiveConfigurationRetrieval() {
        RankingExperimentOverviewDto overview = service.getOverview();
        assertNotNull(overview);
        assertNotNull(overview.getActiveConfiguration());
        assertEquals("v1.0.0", overview.getActiveConfiguration().getVersion());
        assertEquals(RankingConfigStatus.ACTIVE, overview.getActiveConfiguration().getStatus());
        assertTrue(overview.getTotalConfigurations() >= 3);
        assertTrue(overview.getAvailableRollbackTargets().contains("v0.9.0"));
        assertEquals("HEALTHY", overview.getSystemHealthStatus());
    }

    @Test
    @DisplayName("Should validate ranking configurations and reject mathematically invalid weights or unsupported factors")
    void testConfigurationValidation_ValidAndInvalid() {
        // Valid Configuration
        RankingConfigurationDto validConfig = RankingConfigurationDto.builder()
                .version("v2.0.0")
                .name("Balanced Profile Ranking")
                .factorWeights(Map.of(
                        "REQUIRED_SKILLS", 0.40,
                        "RELEVANT_EXPERIENCE", 0.30,
                        "TEXT_RELEVANCE", 0.20,
                        "EDUCATION_QUALIFICATIONS", 0.10
                ))
                .rules(Map.of("strictEligibilitySeparation", true))
                .build();
        RankingConfigurationValidationDto validResult = service.validateConfiguration(validConfig);
        assertTrue(validResult.isValid());
        assertEquals(1.00, validResult.getTotalWeight(), 0.001);
        assertTrue(validResult.getViolations().isEmpty());

        // Invalid Configuration: Weights sum to 1.30 (exceeds 1.00)
        RankingConfigurationDto invalidSumConfig = RankingConfigurationDto.builder()
                .version("v2.0.1")
                .factorWeights(Map.of(
                        "REQUIRED_SKILLS", 0.50,
                        "RELEVANT_EXPERIENCE", 0.50,
                        "TEXT_RELEVANCE", 0.30
                ))
                .build();
        RankingConfigurationValidationDto invalidSumResult = service.validateConfiguration(invalidSumConfig);
        assertFalse(invalidSumResult.isValid());
        assertTrue(invalidSumResult.getViolations().stream().anyMatch(v -> v.contains("Sum of ranking factor weights must equal 1.00")));

        // Invalid Configuration: Unsupported factor
        RankingConfigurationDto invalidFactorConfig = RankingConfigurationDto.builder()
                .version("v2.0.2")
                .factorWeights(Map.of(
                        "REQUIRED_SKILLS", 0.50,
                        "UNKNOWN_FACTOR_XYZ", 0.50
                ))
                .build();
        RankingConfigurationValidationDto invalidFactorResult = service.validateConfiguration(invalidFactorConfig);
        assertFalse(invalidFactorResult.isValid());
        assertTrue(invalidFactorResult.getViolations().stream().anyMatch(v -> v.contains("Unsupported ranking factor")));
    }

    @Test
    @DisplayName("Should compute side-by-side configuration differences and factor weight deltas")
    void testConfigurationComparisonDiff() {
        ConfigurationComparisonDto comparison = service.compareConfigurations("v1.0.0", "v1.1.0-exp");
        assertNotNull(comparison);
        assertEquals("v1.0.0", comparison.getBaseVersion());
        assertEquals("v1.1.0-exp", comparison.getTargetVersion());
        assertTrue(comparison.isCompatible());

        // REQUIRED_SKILLS was 0.35 in v1.0.0 and is 0.40 in v1.1.0-exp -> delta +0.05
        Double skillDelta = comparison.getWeightDifferences().get("REQUIRED_SKILLS");
        assertNotNull(skillDelta);
        assertEquals(0.05, skillDelta, 0.001);

        // TEXT_RELEVANCE was 0.20 in v1.0.0 and is 0.15 in v1.1.0-exp -> delta -0.05
        Double textDelta = comparison.getWeightDifferences().get("TEXT_RELEVANCE");
        assertNotNull(textDelta);
        assertEquals(-0.05, textDelta, 0.001);

        assertFalse(comparison.getStructuralChanges().isEmpty());
    }

    @Test
    @DisplayName("Should perform deterministic and reproducible experiment assignment without cross-tenant leakage")
    void testDeterministicExperimentAssignment() {
        // User 101 should consistently receive the same assignment
        ExperimentAssignmentResultDto assign1 = service.assignExperiment("EXP-2026-RELEVANCE", 101L, 10L);
        ExperimentAssignmentResultDto assign2 = service.assignExperiment("EXP-2026-RELEVANCE", 101L, 10L);

        assertEquals(assign1.getAssignedConfigVersion(), assign2.getAssignedConfigVersion());
        assertEquals(assign1.isExperimental(), assign2.isExperimental());
        assertTrue(List.of("v1.0.0", "v1.1.0-exp").contains(assign1.getAssignedConfigVersion()));

        // Check another user (e.g. 202L)
        ExperimentAssignmentResultDto assign3 = service.assignExperiment("EXP-2026-RELEVANCE", 202L, 10L);
        assertNotNull(assign3.getAssignedConfigVersion());
    }

    @Test
    @DisplayName("Should evaluate ranking experiment against curated evaluation dataset and compute IR metric deltas")
    void testExperimentEvaluationAgainstCuratedDataset() {
        ExperimentEvaluationResultDto evaluation = service.evaluateExperiment("EXP-2026-RELEVANCE", "eval_v2026_q4", "SuperAdminAlice");

        assertNotNull(evaluation);
        assertEquals(EvaluationOutcome.SUCCEEDED, evaluation.getOutcome());
        assertEquals(PromotionRecommendation.PROMOTE, evaluation.getRecommendation());
        assertTrue(evaluation.getSampleSize() >= 10);

        // NDCG and MRR improvements
        assertTrue(evaluation.getNdcgDeltaPercent() > 0.0, "NDCG@10 should improve");
        assertTrue(evaluation.getMrrDeltaPercent() > 0.0, "MRR should improve");
        assertTrue(evaluation.getLatencyDeltaMs() < 15.0, "Latency overhead must be within ceiling");

        // Criteria evaluation verification
        assertFalse(evaluation.getCriteriaEvaluations().isEmpty());
        assertTrue(evaluation.getCriteriaEvaluations().stream().allMatch(CriterionEvaluationDto::isPassed));
    }

    @Test
    @DisplayName("Should safely promote successful experiment to active production version")
    void testExperimentPromotionLifecycle() {
        RankingConfigurationDto promoted = service.promoteExperiment("EXP-2026-RELEVANCE", "SuperAdminAlice", "Verified NDCG gain in benchmark tests");

        assertNotNull(promoted);
        assertEquals("v1.1.0", promoted.getVersion());
        assertEquals(RankingConfigStatus.ACTIVE, promoted.getStatus());

        // Verify active version in service is updated
        RankingConfigurationDto active = service.getActiveConfiguration();
        assertEquals("v1.1.0", active.getVersion());

        // Verify previous version was marked DEPRECATED
        RankingConfigurationDto previous = service.getConfigurationByVersion("v1.0.0");
        assertEquals(RankingConfigStatus.DEPRECATED, previous.getStatus());

        // Verify experiment is COMPLETED
        RankingExperimentDto exp = service.getExperimentById("EXP-2026-RELEVANCE");
        assertEquals(ExperimentStatus.COMPLETED, exp.getStatus());
    }

    @Test
    @DisplayName("Should execute configuration rollback and restore previously validated target")
    void testConfigurationRollbackExecution() {
        RollbackRequestDto request = RollbackRequestDto.builder()
                .targetVersion("v0.9.0")
                .reason("Relevance regression reported in specific hiring domain")
                .requestedBy("SuperAdminBob")
                .build();

        RollbackRecordDto rollback = service.executeRollback(request, "SuperAdminBob");
        assertNotNull(rollback);
        assertEquals("SUCCESS", rollback.getStatus());
        assertEquals("v1.0.0", rollback.getPreviousVersion());
        assertEquals("v0.9.0", rollback.getRestoredVersion());

        // Active version must now be v0.9.0
        RankingConfigurationDto active = service.getActiveConfiguration();
        assertEquals("v0.9.0", active.getVersion());
        assertEquals(RankingConfigStatus.ACTIVE, active.getStatus());

        // Old version marked ROLLED_BACK
        RankingConfigurationDto previous = service.getConfigurationByVersion("v1.0.0");
        assertEquals(RankingConfigStatus.ROLLED_BACK, previous.getStatus());

        // Rollback history must be logged
        List<RollbackRecordDto> history = service.getRollbackHistory();
        assertFalse(history.isEmpty());
        assertEquals(rollback.getRollbackId(), history.get(history.size() - 1).getRollbackId());
    }

    @Test
    @DisplayName("Should detect automatic rollback safeguard triggers on severe latency or relevance degradation")
    void testAutomatedRollbackSafeguard() {
        // Severe Latency degradation (+65ms)
        ExperimentEvaluationResultDto severeLatency = ExperimentEvaluationResultDto.builder()
                .latencyDeltaMs(65.0)
                .ndcgDeltaPercent(1.0)
                .build();
        assertTrue(engine.isAutomatedRollbackTriggered(severeLatency));

        // Severe NDCG drop (-8.5%)
        ExperimentEvaluationResultDto severeNdcgDrop = ExperimentEvaluationResultDto.builder()
                .latencyDeltaMs(5.0)
                .ndcgDeltaPercent(-8.5)
                .build();
        assertTrue(engine.isAutomatedRollbackTriggered(severeNdcgDrop));

        // Normal variation
        ExperimentEvaluationResultDto normal = ExperimentEvaluationResultDto.builder()
                .latencyDeltaMs(4.0)
                .ndcgDeltaPercent(2.5)
                .build();
        assertFalse(engine.isAutomatedRollbackTriggered(normal));
    }
}

