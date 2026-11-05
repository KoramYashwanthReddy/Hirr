package com.hyrrapp.modules.search.zeroresult;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.suggestion.CanonicalJobTitleDictionary;
import com.hyrrapp.modules.search.suggestion.CanonicalLocationDictionary;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary;
import com.hyrrapp.modules.search.suggestion.DeterministicNlpAssistanceEngine;
import com.hyrrapp.modules.search.zeroresult.SearchZeroResultDtos.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SearchZeroResultRecoveryTest {

    private CanonicalSkillDictionary skillDictionary;
    private CanonicalJobTitleDictionary jobTitleDictionary;
    private CanonicalLocationDictionary locationDictionary;
    private DeterministicNlpAssistanceEngine nlpEngine;
    private DeterministicRecoveryAnalysisEngine analysisEngine;

    @Mock
    private SearchRecoveryAuditRepository auditRepository;

    private SearchZeroResultRecoveryService recoveryService;
    private UserPrincipal testUser;

    @BeforeEach
    void setUp() {
        skillDictionary = new CanonicalSkillDictionary();
        jobTitleDictionary = new CanonicalJobTitleDictionary();
        locationDictionary = new CanonicalLocationDictionary();
        nlpEngine = new DeterministicNlpAssistanceEngine(skillDictionary, jobTitleDictionary, locationDictionary);
        analysisEngine = new DeterministicRecoveryAnalysisEngine(skillDictionary, jobTitleDictionary, locationDictionary, nlpEngine);
        recoveryService = new SearchZeroResultRecoveryServiceImpl(analysisEngine, auditRepository);

        testUser = UserPrincipal.builder()
                .id(501L)
                .email("recruiter@careertrack.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();
    }

    @Test
    void testClassify_ZeroResults() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Java")
                .domain("JOB")
                .totalResults(0)
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        assertEquals(ZeroResultClassification.ZERO_RESULTS, classification);
    }

    @Test
    void testClassify_LowResults() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Golang Kubernetes")
                .domain("CANDIDATE")
                .totalResults(2)
                .lowResultThreshold(3)
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        assertEquals(ZeroResultClassification.LOW_RESULTS, classification);
    }

    @Test
    void testClassify_SearchError() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Python")
                .domain("JOB")
                .isError(true)
                .errorMessage("OpenSearch cluster timeout")
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        assertEquals(ZeroResultClassification.SEARCH_ERROR, classification);
    }

    @Test
    void testClassify_InvalidQuery() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("title:\"Senior Java Developer")
                .domain("JOB")
                .totalResults(0)
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        assertEquals(ZeroResultClassification.INVALID_QUERY, classification);
    }

    @Test
    void testClassify_FilteredOut() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Java Developer")
                .domain("CANDIDATE")
                .totalResults(0)
                .activeFilters(Map.of(
                        "location", "Hyderabad",
                        "minExp", 10,
                        "employmentType", "CONTRACT"
                ))
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        assertEquals(ZeroResultClassification.FILTERED_OUT, classification);
    }

    @Test
    void testClassify_NoRecoveryRequired() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Java")
                .domain("JOB")
                .totalResults(15)
                .lowResultThreshold(3)
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        assertEquals(ZeroResultClassification.NO_RECOVERY_REQUIRED, classification);

        RecoveryAnalysisResponse response = recoveryService.analyzeUnsuccessfulSearch(request, testUser);
        assertFalse(response.isRecoveryAvailable());
        assertTrue(response.getRecommendations().isEmpty());
    }

    @Test
    void testSyntaxRecovery_UnclosedQuote() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("title:\"Lead Architect")
                .domain("JOB")
                .totalResults(0)
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        List<RecoveryRecommendationDto> recs = analysisEngine.analyzeAndRecommend(request, classification);

        assertFalse(recs.isEmpty());
        RecoveryRecommendationDto quoteRec = recs.get(0);
        assertEquals("rec_syntax_quote", quoteRec.getRecommendationId());
        assertEquals("title:\"Lead Architect\"", quoteRec.getProposedQuery());
        assertEquals(1, quoteRec.getPriority());
    }

    @Test
    void testBooleanSimplification() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Java AND Spring Boot AND PostgreSQL AND Docker")
                .domain("CANDIDATE")
                .totalResults(0)
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        List<RecoveryRecommendationDto> recs = analysisEngine.analyzeAndRecommend(request, classification);

        assertTrue(recs.stream().anyMatch(r -> r.getCategory() == RecoveryCategory.BOOLEAN_SIMPLIFICATION));
        RecoveryRecommendationDto boolRec = recs.stream()
                .filter(r -> r.getCategory() == RecoveryCategory.BOOLEAN_SIMPLIFICATION)
                .findFirst()
                .orElse(null);

        assertNotNull(boolRec);
        assertTrue(boolRec.getProposedQuery().contains(" OR "));
        assertFalse(boolRec.getProposedQuery().contains(" AND "));
    }

    @Test
    void testLocationExpansion_CityToRegionAndRemote() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Backend Engineer")
                .domain("JOB")
                .totalResults(0)
                .activeFilters(Map.of("location", "Hyderabad"))
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        List<RecoveryRecommendationDto> recs = analysisEngine.analyzeAndRecommend(request, classification);

        assertTrue(recs.stream().anyMatch(r -> r.getCategory() == RecoveryCategory.LOCATION_EXPANSION));
        RecoveryRecommendationDto locRec = recs.stream()
                .filter(r -> "rec_loc_broaden".equals(r.getRecommendationId()))
                .findFirst()
                .orElse(null);

        assertNotNull(locRec);
        assertTrue(locRec.getProposedCondition().contains("Telangana"));

        RecoveryRecommendationDto remoteRec = recs.stream()
                .filter(r -> "rec_loc_remote".equals(r.getRecommendationId()))
                .findFirst()
                .orElse(null);
        assertNotNull(remoteRec);
        assertTrue(remoteRec.getProposedCondition().contains("Remote - India"));
    }

    @Test
    void testExperienceAdjustment_InversionAndNarrowRange() {
        // Test inverted range
        RecoveryAnalysisRequest invRequest = RecoveryAnalysisRequest.builder()
                .query("Java")
                .domain("CANDIDATE")
                .totalResults(0)
                .activeFilters(Map.of("minExp", 8, "maxExp", 4))
                .build();

        ZeroResultClassification invClass = analysisEngine.classify(invRequest);
        List<RecoveryRecommendationDto> invRecs = analysisEngine.analyzeAndRecommend(invRequest, invClass);

        assertTrue(invRecs.stream().anyMatch(r -> "rec_exp_inversion".equals(r.getRecommendationId())));

        // Test narrow bracket (5-6 yrs)
        RecoveryAnalysisRequest narrowRequest = RecoveryAnalysisRequest.builder()
                .query("Java")
                .domain("CANDIDATE")
                .totalResults(1)
                .activeFilters(Map.of("minExp", 5, "maxExp", 6))
                .build();

        ZeroResultClassification narrowClass = analysisEngine.classify(narrowRequest);
        List<RecoveryRecommendationDto> narrowRecs = analysisEngine.analyzeAndRecommend(narrowRequest, narrowClass);

        RecoveryRecommendationDto widenRec = narrowRecs.stream()
                .filter(r -> "rec_exp_widen".equals(r.getRecommendationId()))
                .findFirst()
                .orElse(null);

        assertNotNull(widenRec);
        assertEquals(4, ((Number) widenRec.getProposedFilters().get("minExp")).intValue());
        assertEquals(8, ((Number) widenRec.getProposedFilters().get("maxExp")).intValue());
    }

    @Test
    void testSkillRelaxation_MultiSkillConjunction() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Developer")
                .domain("CANDIDATE")
                .totalResults(0)
                .activeFilters(Map.of("skills", List.of("Java", "Spring Boot", "Docker", "Kubernetes")))
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        List<RecoveryRecommendationDto> recs = analysisEngine.analyzeAndRecommend(request, classification);

        assertTrue(recs.stream().anyMatch(r -> "rec_skill_relax_and".equals(r.getRecommendationId())));
        RecoveryRecommendationDto skillRec = recs.stream()
                .filter(r -> "rec_skill_relax_and".equals(r.getRecommendationId()))
                .findFirst()
                .orElse(null);

        assertNotNull(skillRec);
        assertTrue(skillRec.getProposedQuery().contains("Java AND (Spring Boot OR Docker OR Kubernetes)"));
    }

    @Test
    void testSkillComplementary_SingleSkill() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Python")
                .domain("CANDIDATE")
                .totalResults(0)
                .activeFilters(Map.of("skills", List.of("Python")))
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        List<RecoveryRecommendationDto> recs = analysisEngine.analyzeAndRecommend(request, classification);

        assertTrue(recs.stream().anyMatch(r -> "rec_skill_complementary".equals(r.getRecommendationId())));
        RecoveryRecommendationDto compRec = recs.stream()
                .filter(r -> "rec_skill_complementary".equals(r.getRecommendationId()))
                .findFirst()
                .orElse(null);

        assertNotNull(compRec);
        assertTrue(compRec.getProposedQuery().contains("Python OR Django"));
    }

    @Test
    void testJobTitleAlternative_CanonicalVariation() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Java Developer")
                .domain("JOB")
                .totalResults(0)
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        List<RecoveryRecommendationDto> recs = analysisEngine.analyzeAndRecommend(request, classification);

        assertTrue(recs.stream().anyMatch(r -> "rec_title_variation".equals(r.getRecommendationId())));
        RecoveryRecommendationDto titleRec = recs.stream()
                .filter(r -> "rec_title_variation".equals(r.getRecommendationId()))
                .findFirst()
                .orElse(null);

        assertNotNull(titleRec);
        assertTrue(titleRec.getProposedQuery().contains("Java Engineer"));
    }

    @Test
    void testNaturalLanguageRefinement() {
        RecoveryAnalysisRequest request = RecoveryAnalysisRequest.builder()
                .query("Java developers with 3 years experience in Hyderabad")
                .domain("CANDIDATE")
                .totalResults(0)
                .build();

        ZeroResultClassification classification = analysisEngine.classify(request);
        List<RecoveryRecommendationDto> recs = analysisEngine.analyzeAndRecommend(request, classification);

        assertTrue(recs.stream().anyMatch(r -> "rec_nlp_structured".equals(r.getRecommendationId())));
        RecoveryRecommendationDto nlpRec = recs.stream()
                .filter(r -> "rec_nlp_structured".equals(r.getRecommendationId()))
                .findFirst()
                .orElse(null);

        assertNotNull(nlpRec);
        assertTrue(nlpRec.getProposedQuery().contains("skill:\"Java\""));
        assertTrue(nlpRec.getProposedQuery().contains("location:\"Hyderabad\""));
    }

    @Test
    void testRecoveryPreview_DiffCalculation() {
        RecoveryPreviewRequest request = RecoveryPreviewRequest.builder()
                .originalQuery("Java AND Spring Boot AND Docker")
                .proposedQuery("Java AND (Spring Boot OR Docker)")
                .originalFilters(Map.of("location", "Hyderabad", "minExp", 5))
                .proposedFilters(Map.of("location", "Telangana, India", "minExp", 4))
                .build();

        RecoveryPreviewResponse response = recoveryService.previewAlternativeQuery(request, testUser);

        assertNotNull(response);
        assertEquals(3, response.getChangedConditionsCount());
        assertTrue(response.isSafeToExecute());
        assertTrue(response.getDiffs().stream().anyMatch(d -> "query_text".equals(d.getConditionKey()) && "MODIFIED".equals(d.getChangeType())));
        assertTrue(response.getDiffs().stream().anyMatch(d -> "location".equals(d.getConditionKey()) && "MODIFIED".equals(d.getChangeType())));
        assertTrue(response.getDiffs().stream().anyMatch(d -> "minExp".equals(d.getConditionKey()) && "MODIFIED".equals(d.getChangeType())));
    }

    @Test
    void testRecordRecoveryAction_AuditPersisted() {
        RecordRecoveryActionRequest request = RecordRecoveryActionRequest.builder()
                .originalQuery("Java Kubernetes")
                .domain("CANDIDATE")
                .resultCount(0)
                .classification("ZERO_RESULTS")
                .selectedRecommendationId("rec_skill_relax_and")
                .selectedCategory("SKILL_RELAXATION")
                .appliedQuery("Java OR Kubernetes")
                .build();

        recoveryService.recordRecoveryAction(request, testUser);

        verify(auditRepository, times(1)).save(any(SearchRecoveryAudit.class));
    }

    @Test
    void testConfigurationDefaults() {
        ZeroResultRecoveryConfig config = recoveryService.getConfiguration(testUser);

        assertNotNull(config);
        assertEquals(3, config.getLowResultThreshold());
        assertEquals(5, config.getMaxRecommendations());
        assertTrue(config.isSkillRelaxationEnabled());
        assertTrue(config.isLocationExpansionEnabled());
        assertTrue(config.isExperienceBroadeningEnabled());
        assertTrue(config.isBooleanSimplificationEnabled());
        assertTrue(config.isNlpRefinementEnabled());
    }
}

