package com.hyrrapp.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.booleanquery.BooleanSearchService;
import com.hyrrapp.search.context.*;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.model.SearchSessionContext;
import com.hyrrapp.search.model.SearchSessionContextSnapshot;
import com.hyrrapp.search.naturallanguage.DeterministicNaturalLanguageParser;
import com.hyrrapp.search.repository.SearchSessionContextRepository;
import com.hyrrapp.search.repository.SearchSessionContextSnapshotRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Enterprise Test Suite for Module 64:
 * Context-Aware Search Query Understanding and Interpretation.
 */
@DisplayName("Module 64 — Context-Aware Search Query Understanding and Interpretation")
class ContextAwareSearchInterpretationTest {

    private SearchSessionContextRepository contextRepository;
    private SearchSessionContextSnapshotRepository snapshotRepository;
    private ContextualRefinementClassifier classifier;
    private DeterministicSearchContextMergeEngine mergeEngine;
    private SearchService searchService;
    private ObjectMapper objectMapper;
    private DefaultSearchContextService contextService;

    private SearchPrincipal recruiterPrincipal;
    private SearchPrincipal candidatePrincipal;

    @BeforeEach
    void setUp() {
        contextRepository = mock(SearchSessionContextRepository.class);
        snapshotRepository = mock(SearchSessionContextSnapshotRepository.class);
        classifier = new ContextualRefinementClassifier();
        DeterministicNaturalLanguageParser nlpParser = new DeterministicNaturalLanguageParser();
        BooleanSearchService booleanSearchService = new BooleanSearchService();
        mergeEngine = new DeterministicSearchContextMergeEngine(nlpParser, booleanSearchService);
        searchService = mock(SearchService.class);
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

        contextService = new DefaultSearchContextService(
                contextRepository,
                snapshotRepository,
                classifier,
                mergeEngine,
                searchService,
                objectMapper
        );

        recruiterPrincipal = SearchPrincipal.of(101L, "recruiter@hyrr.com", "RECRUITER", 1000L);
        candidatePrincipal = SearchPrincipal.of(201L, "candidate@hyrr.com", "CANDIDATE", 2000L);
    }

    @Nested
    @DisplayName("1. Context Creation and Domain Continuity")
    class ContextCreationAndDomain {

        @Test
        @DisplayName("Initial search establishes context with domain, skills, and tenant ownership")
        void testInitialSearchCreatesContext() {
            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-1")
                    .query("Java developers in Hyderabad")
                    .domain(SearchEntityType.CANDIDATE)
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview).isNotNull();
            assertThat(preview.isRefinement()).isFalse();
            assertThat(preview.getDomain()).isEqualTo(SearchEntityType.CANDIDATE);
            assertThat(preview.getUpdatedContext().getSkills()).contains("Java");
            assertThat(preview.getUpdatedContext().getLocations()).contains("Hyderabad");
            assertThat(preview.getCompiledBooleanQuery()).contains("skills:\"Java\"");
            assertThat(preview.getCompiledBooleanQuery()).contains("location:\"Hyderabad\"");

            verify(contextRepository, times(1)).save(any(SearchSessionContext.class));
            verify(snapshotRepository, times(1)).save(any(SearchSessionContextSnapshot.class));
        }

        @Test
        @DisplayName("Example 4: Domain continuity is preserved on follow-up refinement")
        void testDomainContinuityPreserved() {
            // Initial Candidate context
            SearchContextStateDto initial = SearchContextStateDto.builder()
                    .sessionId("sess-domain")
                    .contextVersion(1)
                    .domain(SearchEntityType.CANDIDATE)
                    .skills(new ArrayList<>(List.of("Java")))
                    .rawQuery("Java candidates")
                    .compiledBooleanQuery("skills:\"Java\"")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            SearchSessionContext entity = SearchSessionContext.builder()
                    .sessionId("sess-domain")
                    .userId(101L)
                    .tenantId(1000L)
                    .domain("CANDIDATE")
                    .structuredContextJson(asJson(initial))
                    .contextVersion(1)
                    .lastOperation("INITIAL_SEARCH")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            when(contextRepository.findByTenantIdAndUserIdAndSessionId(1000L, 101L, "sess-domain"))
                    .thenReturn(Optional.of(entity));

            // Follow-up: "Only senior profiles"
            ContextualInterpretationRequest followUp = ContextualInterpretationRequest.builder()
                    .sessionId("sess-domain")
                    .query("Only senior profiles")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(followUp, recruiterPrincipal);

            assertThat(preview.isRefinement()).isTrue();
            assertThat(preview.getDomain()).isEqualTo(SearchEntityType.CANDIDATE); // Domain preserved!
            assertThat(preview.getUpdatedContext().getSeniority()).isEqualTo("SENIOR");
            assertThat(preview.getUpdatedContext().getSkills()).contains("Java");
        }
    }

    @Nested
    @DisplayName("2. Contextual Refinement Operations (ADD, REMOVE, EXCLUDE, REPLACE)")
    class ContextualRefinementOperations {

        private SearchContextStateDto setupExistingContext(String sessionId, List<String> skills, List<String> locs) {
            SearchContextStateDto state = SearchContextStateDto.builder()
                    .sessionId(sessionId)
                    .contextVersion(1)
                    .domain(SearchEntityType.CANDIDATE)
                    .skills(new ArrayList<>(skills))
                    .locations(new ArrayList<>(locs))
                    .rawQuery("initial search")
                    .compiledBooleanQuery("skills:\"Java\"")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            SearchSessionContext entity = SearchSessionContext.builder()
                    .sessionId(sessionId)
                    .userId(101L)
                    .tenantId(1000L)
                    .domain("CANDIDATE")
                    .structuredContextJson(asJson(state))
                    .contextVersion(1)
                    .lastOperation("INITIAL_SEARCH")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            when(contextRepository.findByTenantIdAndUserIdAndSessionId(1000L, 101L, sessionId))
                    .thenReturn(Optional.of(entity));

            return state;
        }

        @Test
        @DisplayName("Example 1: Contextual refinement ADD — 'Java developers' -> 'With Spring Boot experience'")
        void testContextualRefinementAddSkill() {
            setupExistingContext("sess-add", List.of("Java"), Collections.emptyList());

            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-add")
                    .query("With Spring Boot experience")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview.isRefinement()).isTrue();
            assertThat(preview.getDetectedOperation()).isEqualTo(ContextRefinementOperation.ADD);
            assertThat(preview.getUpdatedContext().getSkills()).containsExactlyInAnyOrder("Java", "Spring Boot");
            assertThat(preview.getCompiledBooleanQuery()).isEqualTo("(skills:\"Java\" AND skills:\"Spring Boot\")");
            assertThat(preview.getRetainedConditions()).contains("Skill: Java");
            assertThat(preview.getAddedConditions()).contains("Skill: Spring Boot");
        }

        @Test
        @DisplayName("Example 2: Filter refinement — 'Java in Hyderabad' -> 'Only those with 5 years experience'")
        void testFilterRefinementExperience() {
            setupExistingContext("sess-filter", List.of("Java"), List.of("Hyderabad"));

            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-filter")
                    .query("Only those with 5 years experience")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview.isRefinement()).isTrue();
            assertThat(preview.getUpdatedContext().getSkills()).contains("Java");
            assertThat(preview.getUpdatedContext().getLocations()).contains("Hyderabad");
            assertThat(preview.getUpdatedContext().getExperience()).isNotNull();
            assertThat(preview.getUpdatedContext().getExperience().getMinYears()).isEqualTo(5);
            assertThat(preview.getCompiledBooleanQuery()).contains("skills:\"Java\"");
            assertThat(preview.getCompiledBooleanQuery()).contains("location:\"Hyderabad\"");
            assertThat(preview.getCompiledBooleanQuery()).contains("experience:>=5");
        }

        @Test
        @DisplayName("Example 3: Contextual exclusion EXCLUDE — 'Java and Python' -> 'Exclude Android developers'")
        void testContextualExclusion() {
            setupExistingContext("sess-ex", List.of("Java", "Python"), Collections.emptyList());

            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-ex")
                    .query("Exclude Android developers")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview.isRefinement()).isTrue();
            assertThat(preview.getDetectedOperation()).isEqualTo(ContextRefinementOperation.EXCLUDE);
            assertThat(preview.getUpdatedContext().getSkills()).containsExactlyInAnyOrder("Java", "Python");
            assertThat(preview.getUpdatedContext().getExcludedSkills()).contains("Android");
            assertThat(preview.getCompiledBooleanQuery()).contains("(skills:\"Java\" AND skills:\"Python\")");
            assertThat(preview.getCompiledBooleanQuery()).contains("NOT skills:\"Android\"");
        }

        @Test
        @DisplayName("Contextual REPLACE: 'Change location to Bengaluru' replaces previous location cleanly")
        void testReplaceLocationRefinement() {
            setupExistingContext("sess-replace-loc", List.of("Java"), List.of("Hyderabad"));

            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-replace-loc")
                    .query("Change location to Bengaluru")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview.isRefinement()).isTrue();
            assertThat(preview.getDetectedOperation()).isEqualTo(ContextRefinementOperation.REPLACE);
            assertThat(preview.getUpdatedContext().getLocations()).containsExactly("Bengaluru");
            assertThat(preview.getUpdatedContext().getLocations()).doesNotContain("Hyderabad");
            assertThat(preview.getModifiedConditions()).contains("Location: Hyderabad -> Bengaluru");
        }

        @Test
        @DisplayName("Contextual REPLACE: 'Replace Python with Kotlin' mutates active skills")
        void testReplaceSkillRefinement() {
            setupExistingContext("sess-replace-skill", List.of("Java", "Python"), Collections.emptyList());

            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-replace-skill")
                    .query("Replace Python with Kotlin")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview.isRefinement()).isTrue();
            assertThat(preview.getUpdatedContext().getSkills()).containsExactlyInAnyOrder("Java", "Kotlin");
            assertThat(preview.getUpdatedContext().getSkills()).doesNotContain("Python");
            assertThat(preview.getModifiedConditions()).contains("Skill: Python -> Kotlin");
        }

        @Test
        @DisplayName("Contextual CLEAR_FILTER: 'Remove location filter' strips location constraint")
        void testClearLocationFilter() {
            setupExistingContext("sess-clear-filter", List.of("Java"), List.of("Hyderabad"));

            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-clear-filter")
                    .query("Remove location filter")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview.isRefinement()).isTrue();
            assertThat(preview.getDetectedOperation()).isEqualTo(ContextRefinementOperation.CLEAR_FILTER);
            assertThat(preview.getUpdatedContext().getLocations()).isEmpty();
            assertThat(preview.getRemovedConditions()).contains("Location filter removed");
        }
    }

    @Nested
    @DisplayName("3. Conflict Detection and Ambiguous Reference Resolution")
    class ConflictsAndAmbiguity {

        @Test
        @DisplayName("Ambiguous reference 'remove that skill' with multiple skills prompts for clarification")
        void testAmbiguousSkillRemovalWithMultipleSkills() {
            SearchContextStateDto state = SearchContextStateDto.builder()
                    .sessionId("sess-ambig")
                    .contextVersion(1)
                    .domain(SearchEntityType.JOB)
                    .skills(new ArrayList<>(List.of("Java", "Python")))
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            SearchSessionContext entity = SearchSessionContext.builder()
                    .sessionId("sess-ambig")
                    .userId(101L)
                    .tenantId(1000L)
                    .domain("JOB")
                    .structuredContextJson(asJson(state))
                    .contextVersion(1)
                    .lastOperation("INITIAL_SEARCH")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            when(contextRepository.findByTenantIdAndUserIdAndSessionId(1000L, 101L, "sess-ambig"))
                    .thenReturn(Optional.of(entity));

            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-ambig")
                    .query("Remove that skill")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview.isRequiresClarification()).isTrue();
            assertThat(preview.getConflictType()).isEqualTo(ContextConflictType.AMBIGUOUS_REFERENCE);
            assertThat(preview.getClarificationPrompt()).contains("Multiple skills are active");
            assertThat(preview.getClarificationPrompt()).contains("Java, Python");

            // Database should NOT be mutated on clarification
            verify(contextRepository, never()).save(any());
        }

        @Test
        @DisplayName("Unambiguous reference 'remove that skill' with single skill removes it cleanly")
        void testUnambiguousSkillRemoval() {
            SearchContextStateDto state = SearchContextStateDto.builder()
                    .sessionId("sess-unambig")
                    .contextVersion(1)
                    .domain(SearchEntityType.JOB)
                    .skills(new ArrayList<>(List.of("Python")))
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            SearchSessionContext entity = SearchSessionContext.builder()
                    .sessionId("sess-unambig")
                    .userId(101L)
                    .tenantId(1000L)
                    .domain("JOB")
                    .structuredContextJson(asJson(state))
                    .contextVersion(1)
                    .lastOperation("INITIAL_SEARCH")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            when(contextRepository.findByTenantIdAndUserIdAndSessionId(1000L, 101L, "sess-unambig"))
                    .thenReturn(Optional.of(entity));

            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-unambig")
                    .query("Remove that skill")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview.isRequiresClarification()).isFalse();
            assertThat(preview.getUpdatedContext().getSkills()).isEmpty();
            assertThat(preview.getRemovedConditions()).contains("Skill: Python");
        }
    }

    @Nested
    @DisplayName("4. Context Lifecycle (RESET, RESTORE, Condition Dismissal)")
    class ContextLifecycleManagement {

        @Test
        @DisplayName("Example 5: RESET clears context and returns fresh baseline state")
        void testContextReset() {
            ContextualInterpretationRequest request = ContextualInterpretationRequest.builder()
                    .sessionId("sess-reset")
                    .query("Start a new search")
                    .build();

            ContextualPreviewDto preview = contextService.interpret(request, recruiterPrincipal);

            assertThat(preview.getDetectedOperation()).isEqualTo(ContextRefinementOperation.RESET);
            assertThat(preview.getUpdatedContext().getSkills()).isEmpty();
            assertThat(preview.getUpdatedContext().getLocations()).isEmpty();
            assertThat(preview.getHumanReadableSummary()).contains("Search context reset to initial state.");
        }

        @Test
        @DisplayName("RESTORE reverts context to previous snapshot in session history")
        void testRestorePreviousSnapshot() {
            SearchSessionContextSnapshot snap1 = SearchSessionContextSnapshot.builder()
                    .sessionId("sess-restore")
                    .userId(101L)
                    .tenantId(1000L)
                    .contextVersion(1)
                    .domain("JOB")
                    .rawQuery("Java developer")
                    .compiledBooleanQuery("skills:\"Java\"")
                    .structuredContextJson("{\"skills\":[\"Java\"],\"locations\":[]}")
                    .operationApplied("INITIAL_SEARCH")
                    .createdAt(LocalDateTime.now().minusMinutes(5))
                    .build();

            SearchSessionContextSnapshot snap2 = SearchSessionContextSnapshot.builder()
                    .sessionId("sess-restore")
                    .userId(101L)
                    .tenantId(1000L)
                    .contextVersion(2)
                    .domain("JOB")
                    .rawQuery("with Spring Boot")
                    .compiledBooleanQuery("(skills:\"Java\" AND skills:\"Spring Boot\")")
                    .structuredContextJson("{\"skills\":[\"Java\",\"Spring Boot\"],\"locations\":[]}")
                    .operationApplied("ADD")
                    .createdAt(LocalDateTime.now().minusMinutes(1))
                    .build();

            when(snapshotRepository.findByTenantIdAndUserIdAndSessionIdOrderByContextVersionDesc(1000L, 101L, "sess-restore"))
                    .thenReturn(List.of(snap2, snap1));

            ContextualPreviewDto restored = contextService.restoreContext("sess-restore", null, recruiterPrincipal);

            assertThat(restored.getDetectedOperation()).isEqualTo(ContextRefinementOperation.RESTORE);
            assertThat(restored.getHumanReadableSummary()).contains("Restored search criteria to version 1");
            assertThat(restored.getUpdatedContext().getSkills()).containsExactly("Java");
        }

        @Test
        @DisplayName("Individual condition dismissal: removeCondition removes skill directly")
        void testIndividualConditionDismissal() {
            SearchContextStateDto state = SearchContextStateDto.builder()
                    .sessionId("sess-dismiss")
                    .contextVersion(1)
                    .domain(SearchEntityType.JOB)
                    .skills(new ArrayList<>(List.of("Java", "PostgreSQL")))
                    .locations(new ArrayList<>(List.of("Hyderabad")))
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            SearchSessionContext entity = SearchSessionContext.builder()
                    .sessionId("sess-dismiss")
                    .userId(101L)
                    .tenantId(1000L)
                    .domain("JOB")
                    .structuredContextJson(asJson(state))
                    .contextVersion(1)
                    .lastOperation("INITIAL_SEARCH")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            when(contextRepository.findByTenantIdAndUserIdAndSessionId(1000L, 101L, "sess-dismiss"))
                    .thenReturn(Optional.of(entity));

            ContextualPreviewDto updated = contextService.removeCondition("sess-dismiss", "skill", "Java", recruiterPrincipal);

            assertThat(updated.getUpdatedContext().getSkills()).containsExactly("PostgreSQL");
            assertThat(updated.getUpdatedContext().getSkills()).doesNotContain("Java");
            assertThat(updated.getRemovedConditions()).contains("Skill: Java");
        }
    }

    @Nested
    @DisplayName("5. Multi-Tenant and User Security Boundaries")
    class MultiTenantAndSecurity {

        @Test
        @DisplayName("Cross-tenant context access attempt returns empty / rejected")
        void testCrossTenantContextIsolation() {
            // Context exists under tenant 1000 and user 101
            when(contextRepository.findByTenantIdAndUserIdAndSessionId(2000L, 201L, "sess-cross"))
                    .thenReturn(Optional.empty());

            // Candidate from tenant 2000 attempts to read context of tenant 1000
            Optional<SearchContextStateDto> ctx = contextService.getActiveContext("sess-cross", candidatePrincipal);

            assertThat(ctx).isEmpty();
        }
    }

    private String asJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
