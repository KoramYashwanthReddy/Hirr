package com.hyrrapp.modules.search.ranking.explain;

import com.hyrrapp.modules.search.ranking.explain.dto.SearchRankingExplainabilityDtos.*;
import com.hyrrapp.modules.search.ranking.explain.service.SearchRankingExplainabilityEngine;
import com.hyrrapp.modules.search.ranking.explain.service.SearchRankingExplainabilityService;
import com.hyrrapp.modules.search.ranking.explain.service.impl.SearchRankingExplainabilityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HUSP Module 80 — Search Ranking Explainability and Decision Transparency Tests")
class SearchRankingExplainabilityTest {

    private SearchRankingExplainabilityEngine engine;
    private SearchRankingExplainabilityService service;

    @BeforeEach
    void setUp() {
        engine = new SearchRankingExplainabilityEngine();
        service = new SearchRankingExplainabilityServiceImpl(engine);
    }

    @Test
    @DisplayName("1. Explain ranking for candidate with exact name and skill matches")
    void testExplainRankingWithExactMatches() {
        RankingExplanationRequest request = RankingExplanationRequest.builder()
                .searchExecutionId("exec_1001")
                .query("Java Spring")
                .entityType("CANDIDATE")
                .entityId(101L)
                .entityName("Java Spring Developer")
                .rankingPosition(1)
                .rawScore(0.95)
                .skills(List.of("Java", "Spring Boot", "PostgreSQL", "Docker"))
                .experienceYears(5.0)
                .location("Bengaluru, India")
                .personalizationActive(false)
                .build();

        RankingExplanationResponse response = service.explainRanking(request, 42L);

        assertNotNull(response);
        assertEquals("exec_1001", response.getSearchExecutionId());
        assertEquals("CANDIDATE", response.getEntityType());
        assertEquals(101L, response.getEntityId());
        assertEquals(1, response.getRankingPosition());
        assertEquals(0.95, response.getFinalScore(), 0.001);
        assertEquals(ExplanationStatus.COMPLETE, response.getExplanationStatus());

        assertNotNull(response.getDecisionTrace());
        assertEquals("v1.0.0", response.getDecisionTrace().getConfigurationVersion());
        assertEquals("ELIGIBLE", response.getDecisionTrace().getEligibilityStatus());
        assertFalse(response.getDecisionTrace().getPersonalizationApplied());

        assertNotNull(response.getFactorContributions());
        assertTrue(response.getFactorContributions().size() >= 4);

        // Verify Text Relevance Factor
        RankingFactorContributionDto textFactor = response.getFactorContributions().stream()
                .filter(f -> f.getCategory() == RankingFactorCategory.TEXT_RELEVANCE)
                .findFirst().orElse(null);
        assertNotNull(textFactor);
        assertTrue(textFactor.getApplied());
        assertTrue(textFactor.getContributionValue() > 0.85);

        // Verify Skills Factor
        RankingFactorContributionDto skillFactor = response.getFactorContributions().stream()
                .filter(f -> f.getCategory() == RankingFactorCategory.RECRUITMENT_MATCHING && f.getFactorName().contains("Skill"))
                .findFirst().orElse(null);
        assertNotNull(skillFactor);
        assertTrue(skillFactor.getApplied());
        assertTrue(skillFactor.getMatchedCriteria().contains("Java"));

        // Verify Narrative
        assertNotNull(response.getNarrativeExplanation());
        assertTrue(response.getNarrativeExplanation().contains("Java Spring Developer"));
    }

    @Test
    @DisplayName("2. Explain ranking with active personalization boosts (Module 71)")
    void testExplainRankingWithPersonalization() {
        RankingExplanationRequest request = RankingExplanationRequest.builder()
                .searchExecutionId("exec_1002")
                .query("Architect")
                .entityType("CANDIDATE")
                .entityId(102L)
                .entityName("Cloud Architect")
                .rankingPosition(2)
                .rawScore(0.90)
                .skills(List.of("AWS", "Kubernetes", "Architecture"))
                .experienceYears(8.0)
                .location("Hyderabad, India")
                .personalizationActive(true)
                .build();

        RankingExplanationResponse response = service.explainRanking(request, 42L);

        assertNotNull(response);
        assertTrue(response.getDecisionTrace().getPersonalizationApplied());

        RankingFactorContributionDto personaFactor = response.getFactorContributions().stream()
                .filter(f -> f.getCategory() == RankingFactorCategory.PERSONALIZATION)
                .findFirst().orElse(null);
        assertNotNull(personaFactor);
        assertTrue(personaFactor.getApplied());
        assertEquals(0.05, personaFactor.getContributionValue(), 0.001);
        assertTrue(personaFactor.getEvidenceText().contains("Personalized ranking boost applied"));
    }

    @Test
    @DisplayName("3. Represent missing criteria and experience requirements accurately")
    void testExplainRankingWithMissingCriteria() {
        RankingExplanationRequest request = RankingExplanationRequest.builder()
                .searchExecutionId("exec_1003")
                .query("Senior Kubernetes Rust Engineer")
                .entityType("CANDIDATE")
                .entityId(103L)
                .entityName("Junior Go Developer")
                .rankingPosition(5)
                .rawScore(0.70)
                .skills(List.of("Go", "Docker"))
                .experienceYears(1.5)
                .location("Remote")
                .personalizationActive(false)
                .build();

        RankingExplanationResponse response = service.explainRanking(request, 42L);

        assertNotNull(response);
        assertFalse(response.getMissingCriteriaSummary().isEmpty());

        RankingFactorContributionDto skillFactor = response.getFactorContributions().stream()
                .filter(f -> f.getCategory() == RankingFactorCategory.RECRUITMENT_MATCHING && f.getFactorName().contains("Skill"))
                .findFirst().orElse(null);
        assertNotNull(skillFactor);
        assertTrue(skillFactor.getMissingCriteria().contains("Rust"));
        assertTrue(skillFactor.getMissingCriteria().contains("Kubernetes"));

        RankingFactorContributionDto expFactor = response.getFactorContributions().stream()
                .filter(f -> f.getCategory() == RankingFactorCategory.RECRUITMENT_MATCHING && f.getFactorName().contains("Experience"))
                .findFirst().orElse(null);
        assertNotNull(expFactor);
        assertFalse(expFactor.getMissingCriteria().isEmpty());
    }

    @Test
    @DisplayName("4. Batch explanation generation across multiple search results")
    void testExplainBatchRanking() {
        RankingExplanationRequest r1 = RankingExplanationRequest.builder()
                .entityId(201L)
                .entityName("Candidate One")
                .rankingPosition(1)
                .rawScore(0.92)
                .skills(List.of("Java"))
                .build();

        RankingExplanationRequest r2 = RankingExplanationRequest.builder()
                .entityId(202L)
                .entityName("Candidate Two")
                .rankingPosition(2)
                .rawScore(0.88)
                .skills(List.of("Python"))
                .build();

        RankingExplanationBatchRequest batchReq = RankingExplanationBatchRequest.builder()
                .query("Backend")
                .searchExecutionId("exec_batch_1")
                .items(List.of(r1, r2))
                .build();

        RankingExplanationBatchResponse batchRes = service.explainBatchRanking(batchReq, 42L);

        assertNotNull(batchRes);
        assertEquals("Backend", batchRes.getQuery());
        assertEquals(2, batchRes.getTotalExplained());
        assertEquals(2, batchRes.getExplanations().size());
        assertEquals(1, batchRes.getExplanations().get(0).getRankingPosition());
        assertEquals(2, batchRes.getExplanations().get(1).getRankingPosition());
    }

    @Test
    @DisplayName("5. Retrieve explainability configuration and factor weights")
    void testGetExplainabilityConfig() {
        RankingExplainabilityConfigDto config = service.getExplainabilityConfig();
        assertNotNull(config);
        assertEquals("v1.0.0", config.getConfigurationVersion());
        assertNotNull(config.getActivePolicyId());
        assertTrue(config.getSupportedFactors().contains("Text & Lexical Relevance"));
        assertTrue(config.getSupportedFactors().contains("Recruitment Skill Alignment"));
        assertTrue(config.getSupportedFactors().contains("Personalized Relevance Boost"));
        assertNotNull(config.getStandardWeights());
        assertTrue(config.getPersonalizationBoostsSupported());
        assertNotNull(config.getDisclaimer());
    }
}

