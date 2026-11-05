package com.hyrrapp.modules.search.quality;

import com.hyrrapp.modules.search.quality.dto.SearchQualityDtos.*;
import com.hyrrapp.modules.search.quality.engine.SearchQualityEvaluationEngine;
import com.hyrrapp.modules.search.quality.service.SearchQualityMonitoringService;
import com.hyrrapp.modules.search.quality.service.impl.SearchQualityMonitoringServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HUSP Module 82 — Search Quality Monitoring and Continuous Evaluation Tests")
class SearchQualityMonitoringTest {

    private SearchQualityEvaluationEngine evaluationEngine;
    private SearchQualityMonitoringService qualityService;

    @BeforeEach
    void setUp() {
        evaluationEngine = new SearchQualityEvaluationEngine();
        qualityService = new SearchQualityMonitoringServiceImpl(evaluationEngine);
    }

    @Test
    @DisplayName("1. Mathematical correctness of Precision@K and edge-case handling")
    void testPrecisionAtK() {
        Set<String> relevantDocs = Set.of("doc_1", "doc_3", "doc_5", "doc_7");
        List<String> retrievedDocs = List.of("doc_1", "doc_2", "doc_3", "doc_4", "doc_5");

        // Top 5 contains doc_1, doc_3, doc_5 -> 3 out of 5 relevant -> 0.60
        double p5 = evaluationEngine.computePrecisionAtK(retrievedDocs, relevantDocs, 5);
        assertEquals(0.600, p5, 0.001);

        // Top 2 contains doc_1 -> 1 out of 2 -> 0.50
        double p2 = evaluationEngine.computePrecisionAtK(retrievedDocs, relevantDocs, 2);
        assertEquals(0.500, p2, 0.001);

        // Edge case: K <= 0 or empty retrieved/relevant sets
        assertEquals(0.0, evaluationEngine.computePrecisionAtK(Collections.emptyList(), relevantDocs, 5));
        assertEquals(0.0, evaluationEngine.computePrecisionAtK(retrievedDocs, Collections.emptySet(), 5));
        assertEquals(0.0, evaluationEngine.computePrecisionAtK(retrievedDocs, relevantDocs, 0));
    }

    @Test
    @DisplayName("2. Mathematical correctness of Recall@K and edge-case handling")
    void testRecallAtK() {
        Set<String> relevantDocs = Set.of("doc_1", "doc_2", "doc_3", "doc_4"); // Total 4 relevant
        List<String> retrievedDocs = List.of("doc_1", "doc_5", "doc_2", "doc_6");

        // Top 3 contains doc_1, doc_2 -> 2 out of 4 relevant -> 0.50
        double r3 = evaluationEngine.computeRecallAtK(retrievedDocs, relevantDocs, 3);
        assertEquals(0.500, r3, 0.001);

        // Top 4 contains doc_1, doc_2 -> 2 out of 4 -> 0.50
        double r4 = evaluationEngine.computeRecallAtK(retrievedDocs, relevantDocs, 4);
        assertEquals(0.500, r4, 0.001);

        // Edge case: empty sets
        assertEquals(0.0, evaluationEngine.computeRecallAtK(retrievedDocs, Collections.emptySet(), 5));
        assertEquals(0.0, evaluationEngine.computeRecallAtK(Collections.emptyList(), relevantDocs, 5));
    }

    @Test
    @DisplayName("3. Mathematical correctness of Mean Reciprocal Rank (MRR)")
    void testMeanReciprocalRank() {
        Set<String> relevantDocs = Set.of("target_doc");

        // Relevant doc at position 1 (index 0) -> MRR = 1.0
        assertEquals(1.0, evaluationEngine.computeMRR(List.of("target_doc", "other_1"), relevantDocs));

        // Relevant doc at position 2 (index 1) -> MRR = 1/2 = 0.5
        assertEquals(0.500, evaluationEngine.computeMRR(List.of("other_1", "target_doc"), relevantDocs), 0.001);

        // Relevant doc at position 4 (index 3) -> MRR = 1/4 = 0.25
        assertEquals(0.250, evaluationEngine.computeMRR(List.of("o1", "o2", "o3", "target_doc"), relevantDocs), 0.001);

        // No relevant doc found -> MRR = 0.0
        assertEquals(0.0, evaluationEngine.computeMRR(List.of("o1", "o2"), relevantDocs));
    }

    @Test
    @DisplayName("4. Mathematical correctness of DCG, IDCG, and NDCG@K graded relevance")
    void testNdcgAtK() {
        Map<String, Double> judgments = new HashMap<>();
        judgments.put("doc_A", 3.0); // Highly Relevant
        judgments.put("doc_B", 2.0); // Relevant
        judgments.put("doc_C", 1.0); // Marginally Relevant
        judgments.put("doc_D", 0.0); // Not Relevant

        // Perfect ranking order: doc_A, doc_B, doc_C -> NDCG must be 1.0
        List<String> perfectOrder = List.of("doc_A", "doc_B", "doc_C", "doc_D");
        double ndcgPerfect = evaluationEngine.computeNDCGAtK(perfectOrder, judgments, 3);
        assertEquals(1.000, ndcgPerfect, 0.001);

        // Suboptimal ranking order: doc_C, doc_B, doc_A -> NDCG must be < 1.0 and > 0.0
        List<String> subOptimal = List.of("doc_C", "doc_B", "doc_A", "doc_D");
        double ndcgSub = evaluationEngine.computeNDCGAtK(subOptimal, judgments, 3);
        assertTrue(ndcgSub < 1.0 && ndcgSub > 0.5, "Inverted ranking order should yield NDCG between 0.5 and 1.0");

        // Edge case: Empty judgments or all zero relevance
        assertEquals(0.0, evaluationEngine.computeNDCGAtK(perfectOrder, Collections.emptyMap(), 3));
        Map<String, Double> allZero = Map.of("doc_A", 0.0, "doc_B", 0.0);
        assertEquals(0.0, evaluationEngine.computeNDCGAtK(perfectOrder, allZero, 3));
    }

    @Test
    @DisplayName("5. Continuous evaluation execution, category metrics, and regression detection")
    void testContinuousEvaluationAndRegressions() {
        ContinuousEvaluationResultDto evalResult = qualityService.runContinuousEvaluation(
                SearchQualityEvaluationEngine.CURRENT_DATASET_VERSION);

        assertNotNull(evalResult);
        assertEquals("COMPLETED", evalResult.getStatus());
        assertNotNull(evalResult.getCategoryMetrics());
        assertFalse(evalResult.getCategoryMetrics().isEmpty());

        // Verify PEOPLE category metrics
        RelevanceMetricsDto peopleMetrics = evalResult.getCategoryMetrics().stream()
                .filter(m -> "PEOPLE".equalsIgnoreCase(m.getCategory()))
                .findFirst()
                .orElse(null);

        assertNotNull(peopleMetrics);
        assertTrue(peopleMetrics.getPrecisionAt10() > 0.0);
        assertTrue(peopleMetrics.getNdcgAt10() > 0.0);
        assertTrue(peopleMetrics.getMrr() > 0.0);

        // Verify Ranking Consistency
        RankingConsistencyDto consistency = evalResult.getRankingConsistency();
        assertNotNull(consistency);
        assertTrue(consistency.getIdenticalOrderRate() >= 95.0);

        // Verify Overview DTO aggregation
        SearchQualityOverviewDto overview = qualityService.getQualityOverview();
        assertNotNull(overview);
        assertTrue(overview.getTotalSearches() > 0);
        assertTrue(overview.getAvgPrecisionAt10() > 0.0);
        assertTrue(overview.getAvgNdcgAt10() > 0.0);
    }

    @Test
    @DisplayName("6. Search quality event telemetry and interaction signal processing")
    void testSearchQualityEventRecording() {
        SearchQualityOverviewDto initial = qualityService.getQualityOverview();
        long initialTotal = initial.getTotalSearches();

        // Record a zero-result search event
        qualityService.recordQualityEvent(SearchQualityEventDto.builder()
                .eventType("SEARCH_ZERO_RESULTS")
                .executionId("exec_test_001")
                .domain("JOB")
                .queryText("RareNicheRoleNonExistent")
                .resultCount(0)
                .build());

        // Record a refinement event
        qualityService.recordQualityEvent(SearchQualityEventDto.builder()
                .eventType("SEARCH_QUERY_REFINED")
                .executionId("exec_test_002")
                .domain("JOB")
                .queryText("RareNicheRole")
                .resultCount(2)
                .build());

        SearchQualityOverviewDto updated = qualityService.getQualityOverview();
        assertEquals(initialTotal + 2, updated.getTotalSearches());
        assertTrue(updated.getZeroResultSearches() > initial.getZeroResultSearches());
    }
}

