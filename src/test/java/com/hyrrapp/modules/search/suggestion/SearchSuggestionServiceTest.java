package com.hyrrapp.modules.search.suggestion;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.history.dto.SearchHistoryDtos.SearchExecutionHistoryDto;
import com.hyrrapp.modules.search.history.service.SearchHistoryService;
import com.hyrrapp.modules.search.personalization.dto.SearchPreferencesDtos.SearchPreferencesDto;
import com.hyrrapp.modules.search.personalization.service.SearchPreferencesService;
import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SearchSuggestionServiceTest {

    private CanonicalSkillDictionary skillDictionary;
    private CanonicalJobTitleDictionary jobTitleDictionary;
    private CanonicalLocationDictionary locationDictionary;
    private DeterministicQueryCorrectionEngine correctionEngine;
    private DeterministicBooleanAssistanceEngine booleanEngine;
    private DeterministicNlpAssistanceEngine nlpEngine;

    @Mock
    private SearchHistoryService historyService;

    @Mock
    private SearchPreferencesService preferencesService;

    private SearchSuggestionService suggestionService;
    private UserPrincipal testUser;

    @BeforeEach
    void setUp() {
        skillDictionary = new CanonicalSkillDictionary();
        jobTitleDictionary = new CanonicalJobTitleDictionary();
        locationDictionary = new CanonicalLocationDictionary();
        correctionEngine = new DeterministicQueryCorrectionEngine();
        booleanEngine = new DeterministicBooleanAssistanceEngine();
        nlpEngine = new DeterministicNlpAssistanceEngine(skillDictionary, jobTitleDictionary, locationDictionary);

        suggestionService = new SearchSuggestionServiceImpl(
                skillDictionary,
                jobTitleDictionary,
                locationDictionary,
                correctionEngine,
                booleanEngine,
                nlpEngine,
                historyService,
                preferencesService
        );

        testUser = UserPrincipal.builder()
                .id(101L)
                .email("recruiter@careertrack.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();
    }

    @Test
    void testSkillSuggestions_ExactAndPrefix() {
        List<SearchSuggestionItemDto> skills = suggestionService.getSkillSuggestions("jav", 5);
        assertNotNull(skills);
        assertFalse(skills.isEmpty());
        assertTrue(skills.stream().anyMatch(s -> s.getText().equalsIgnoreCase("Java")));
        assertEquals(SuggestionCategory.SKILL, skills.get(0).getCategory());
    }

    @Test
    void testSkillSynonymMapping() {
        var k8sMatches = skillDictionary.findMatches("k8s", 5);
        assertFalse(k8sMatches.isEmpty());
        assertEquals("Kubernetes", k8sMatches.get(0).name());

        var tsMatches = skillDictionary.findMatches("ts", 5);
        assertFalse(tsMatches.isEmpty());
        assertEquals("TypeScript", tsMatches.get(0).name());
    }

    @Test
    void testJobTitleSuggestions_SeniorityPreserved() {
        List<SearchSuggestionItemDto> titles = suggestionService.getJobTitleSuggestions("Software Engineer", 10);
        assertNotNull(titles);
        assertFalse(titles.isEmpty());
        assertTrue(titles.stream().anyMatch(t -> t.getText().equals("Software Engineer")));
        assertTrue(titles.stream().anyMatch(t -> t.getText().equals("Senior Software Engineer")));
        assertTrue(titles.stream().anyMatch(t -> t.getText().equals("Staff Software Engineer")));
    }

    @Test
    void testLocationSuggestions_HierarchyAndRemote() {
        List<SearchSuggestionItemDto> locs = suggestionService.getLocationSuggestions("Bengaluru", 5);
        assertFalse(locs.isEmpty());
        assertEquals("Bengaluru", locs.get(0).getText());
        assertTrue(locs.get(0).getDisplayText().contains("Karnataka"));

        List<SearchSuggestionItemDto> remoteLocs = suggestionService.getLocationSuggestions("Remote", 5);
        assertFalse(remoteLocs.isEmpty());
        assertTrue(remoteLocs.stream().anyMatch(l -> l.getText().equalsIgnoreCase("Remote")));
    }

    @Test
    void testDeterministicSpellCorrections() {
        List<QueryCorrectionDto> corrections = correctionEngine.findCorrections("sprng developer in bangalore");
        assertNotNull(corrections);
        assertFalse(corrections.isEmpty());
        assertTrue(corrections.stream().anyMatch(c -> c.getSuggestedCorrection().equals("Spring Boot")));
        assertTrue(corrections.stream().anyMatch(c -> c.getSuggestedCorrection().equals("Bengaluru")));
    }

    @Test
    void testNumericRangeInversionCorrection() {
        List<QueryCorrectionDto> corrections = correctionEngine.findCorrections("Java experience:5-3");
        assertNotNull(corrections);
        assertFalse(corrections.isEmpty());
        assertTrue(corrections.stream().anyMatch(c -> "RANGE_INVERSION".equals(c.getCorrectionType())));
        assertTrue(corrections.stream().anyMatch(c -> c.getSuggestedCorrection().equals("experience:3-5")));
    }

    @Test
    void testSyntaxClosureCorrections() {
        List<QueryCorrectionDto> quoteCorrections = correctionEngine.findCorrections("title:\"Senior Java");
        assertTrue(quoteCorrections.stream().anyMatch(c -> "SYNTAX_CLOSURE".equals(c.getCorrectionType())));

        List<QueryCorrectionDto> parenCorrections = correctionEngine.findCorrections("(Java OR Python");
        assertTrue(parenCorrections.stream().anyMatch(c -> "SYNTAX_CLOSURE".equals(c.getCorrectionType())));
    }

    @Test
    void testBooleanAssistance_SyntaxValidationAndNextTokens() {
        BooleanAssistanceResponse validResp = booleanEngine.evaluate(
                BooleanAssistanceRequest.builder().query("Java AND Python").build()
        );
        assertTrue(validResp.isValid());
        assertNull(validResp.getSyntaxError());
        assertTrue(validResp.getNextExpectedTokens().contains("AND") || validResp.getNextExpectedTokens().contains("OR"));

        BooleanAssistanceResponse danglingResp = booleanEngine.evaluate(
                BooleanAssistanceRequest.builder().query("Java AND").build()
        );
        assertFalse(danglingResp.isValid());
        assertNotNull(danglingResp.getSyntaxError());
        assertTrue(danglingResp.getNextExpectedTokens().contains("TERM"));
    }

    @Test
    void testNlpAssistance_ExtractionAndStructuredQuery() {
        NlpAssistanceResponse nlp = nlpEngine.evaluate(
                NlpAssistanceRequest.builder().query("Java developers with 3 years experience in Hyderabad").build()
        );
        assertTrue(nlp.isNaturalLanguage());
        assertEquals("FIND_CANDIDATES", nlp.getDetectedIntent());
        assertEquals("Java Developer", nlp.getExtractedTitle());
        assertEquals(3, nlp.getMinExperience());
        assertEquals("Hyderabad", nlp.getExtractedLocation());
        assertTrue(nlp.getExtractedSkills().contains("Java"));
        assertNotNull(nlp.getSuggestedStructuredQuery());
        assertTrue(nlp.getSuggestedStructuredQuery().contains("skill:\"Java\""));
        assertTrue(nlp.getSuggestedStructuredQuery().contains("experience>=3"));
    }

    @Test
    void testContextualSuggestions_ComplementarySkills() {
        ContextualSuggestionResponse resp = suggestionService.getContextualSuggestions(
                ContextualSuggestionRequest.builder()
                        .domain("CANDIDATE")
                        .selectedSkills(List.of("Java"))
                        .build(),
                testUser
        );
        assertNotNull(resp);
        assertFalse(resp.getSuggestedSkills().isEmpty());
        assertTrue(resp.getSuggestedSkills().stream().anyMatch(s -> s.getText().equals("Spring Boot") || s.getText().equals("Microservices")));
    }

    @Test
    void testUnifiedSuggestionResponse_MultiCategoryAndRanking() {
        when(preferencesService.getPreferences(any())).thenReturn(
                SearchPreferencesDto.builder()
                        .personalizationEnabled(true)
                        .preferredSkills(List.of("Java"))
                        .preferredLocations(List.of("Bengaluru"))
                        .build()
        );

        when(historyService.getHistory(any(), any(), any(), any(), any(), any(), any())).thenReturn(
                new PageImpl<>(List.of(
                        SearchExecutionHistoryDto.builder()
                                .executionId("exec_1")
                                .queryText("Java AND Spring Boot")
                                .executedAt(LocalDateTime.now())
                                .build()
                ))
        );

        SearchSuggestionResponse response = suggestionService.getSuggestions("Jav", "ALL", "JOB", 10, testUser);

        assertNotNull(response);
        assertEquals("Jav", response.getQuery());
        assertFalse(response.getSuggestions().isEmpty());
        assertTrue(response.getTotalMatches() > 0);
        assertTrue(response.getDurationMs() >= 0);
        // Verify skill presence
        assertTrue(response.getSuggestions().stream().anyMatch(s -> s.getCategory() == SuggestionCategory.SKILL));
    }
}

