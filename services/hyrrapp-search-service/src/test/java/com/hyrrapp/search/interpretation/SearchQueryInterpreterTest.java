package com.hyrrapp.search.interpretation;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldQueryBuilder;
import com.hyrrapp.search.retrieval.SearchIndexAliasResolver;
import com.hyrrapp.search.retrieval.SearchableFieldCatalog;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch._types.query_dsl.BoolQuery;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch.core.SearchRequest;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 21 — Query Interpretation, Synonyms, and Typographical Recovery Unit Tests")
class SearchQueryInterpreterTest {

    private DefaultSearchQueryNormalizer normalizer;
    private GovernedSynonymDictionary synonymDictionary;
    private TypoRecoveryEngine typoRecoveryEngine;
    private SearchQueryInterpretationProperties properties;
    private DefaultSearchQueryInterpreter interpreter;
    private OpenSearchMultiFieldQueryBuilder queryBuilder;

    @BeforeEach
    void setUp() {
        normalizer = new DefaultSearchQueryNormalizer();
        synonymDictionary = new GovernedSynonymDictionary(normalizer);
        typoRecoveryEngine = new TypoRecoveryEngine();
        properties = new SearchQueryInterpretationProperties();
        interpreter = new DefaultSearchQueryInterpreter(properties, synonymDictionary, typoRecoveryEngine);

        SearchEntityRegistry entityRegistry = new SearchEntityRegistry();
        CanonicalIndexRegistry indexRegistry = new CanonicalIndexRegistry();
        SearchableFieldCatalog fieldCatalog = new SearchableFieldCatalog();
        SearchIndexAliasResolver aliasResolver = new SearchIndexAliasResolver(entityRegistry, indexRegistry);
        OpenSearchProperties openSearchProperties = new OpenSearchProperties();
        queryBuilder = new OpenSearchMultiFieldQueryBuilder(aliasResolver, fieldCatalog, openSearchProperties);
    }

    @Test
    @DisplayName("1. Governed synonym recognition expands bidirectional rules while preserving original normalized query")
    void testBidirectionalSynonymRecognitionAndOriginalPreservation() {
        NormalizedSearchQuery norm = normalizer.normalize("Senior Software Developer");
        InterpretedSearchQuery interpreted = interpreter.interpret(norm, List.of(SearchEntityType.JOB));

        assertThat(interpreted.getOriginalNormalizedQuery()).isSameAs(norm);
        assertThat(interpreted.getOriginalNormalizedQuery().getNormalizedMatchingQuery())
                .isEqualTo("senior software developer");
        assertThat(interpreted.getOutcome()).isEqualTo(QueryInterpretationOutcome.SYNONYM_EXPANDED);
        assertThat(interpreted.getSynonymAlternatives()).containsExactly("senior software engineer");
        assertThat(interpreted.getAppliedSynonymRuleIds()).containsExactly("SYN-JOB-001");
    }

    @Test
    @DisplayName("2. Directional synonym rules expand only in the configured direction (k8s -> kubernetes, not reverse)")
    void testDirectionalSynonymExpansion() {
        NormalizedSearchQuery k8sNorm = normalizer.normalize("k8s architect");
        InterpretedSearchQuery k8sInterpreted = interpreter.interpret(k8sNorm, List.of(SearchEntityType.JOB));
        assertThat(k8sInterpreted.getSynonymAlternatives()).containsExactly("kubernetes architect");
        assertThat(k8sInterpreted.getAppliedSynonymRuleIds()).containsExactly("SYN-TECH-007");

        NormalizedSearchQuery kubeNorm = normalizer.normalize("kubernetes architect");
        InterpretedSearchQuery kubeInterpreted = interpreter.interpret(kubeNorm, List.of(SearchEntityType.JOB));
        assertThat(kubeInterpreted.getSynonymAlternatives()).isEmpty();
        assertThat(kubeInterpreted.getOutcome()).isEqualTo(QueryInterpretationOutcome.ORIGINAL_ONLY);
    }

    @Test
    @DisplayName("3. Entity-type scoping restricts synonym rules to approved target entity types")
    void testEntityScopedSynonymExpansion() {
        NormalizedSearchQuery resumeNorm = normalizer.normalize("java resume");

        // SYN-DOC-003 ('resume' <-> 'cv', 'curriculum vitae') applies to DOCUMENT and CANDIDATE, NOT COMPANY
        InterpretedSearchQuery docInterpreted = interpreter.interpret(resumeNorm, List.of(SearchEntityType.DOCUMENT));
        assertThat(docInterpreted.getSynonymAlternatives()).containsExactly("java cv", "java curriculum vitae");

        InterpretedSearchQuery companyInterpreted = interpreter.interpret(resumeNorm, List.of(SearchEntityType.COMPANY));
        assertThat(companyInterpreted.getSynonymAlternatives()).isEmpty();
        assertThat(companyInterpreted.getOutcome()).isEqualTo(QueryInterpretationOutcome.ORIGINAL_ONLY);
    }

    @Test
    @DisplayName("4. Non-recursive single-pass guarantee prevents synonym chaining and enforces maxSynonymAlternatives")
    void testNonRecursiveSinglePassAndMaxAlternativesCap() {
        // Configure two rules where Rule A expands 'alpha' -> 'beta', and Rule B expands 'beta' -> 'gamma'
        synonymDictionary.loadRules(List.of(
                SynonymRule.builder()
                        .ruleId("SYN-CHAIN-001")
                        .canonicalTerm("alpha")
                        .alternatives(List.of("beta", "delta", "epsilon"))
                        .direction(SynonymDirection.DIRECTIONAL)
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build(),
                SynonymRule.builder()
                        .ruleId("SYN-CHAIN-002")
                        .canonicalTerm("beta")
                        .alternatives(List.of("gamma"))
                        .direction(SynonymDirection.DIRECTIONAL)
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build()
        ));

        properties.setMaxSynonymAlternatives(2);
        NormalizedSearchQuery norm = normalizer.normalize("alpha");
        InterpretedSearchQuery interpreted = interpreter.interpret(norm, List.of(SearchEntityType.JOB));

        // Must never chain 'alpha' -> 'beta' -> 'gamma', and must cap at 2 alternatives
        assertThat(interpreted.getSynonymAlternatives()).containsExactly("beta", "delta");
        assertThat(interpreted.getSynonymAlternatives()).doesNotContain("gamma");
    }

    @Test
    @DisplayName("5. GovernedSynonymDictionary rejects invalid, duplicate, self-referential, or DSL-injected rules atomically")
    void testInvalidSynonymConfigurationRejection() {
        // Duplicate rule IDs
        assertThatThrownBy(() -> synonymDictionary.loadRules(List.of(
                SynonymRule.builder().ruleId("SYN-DUP-001").canonicalTerm("dev").alternatives(List.of("developer")).version(1).build(),
                SynonymRule.builder().ruleId("SYN-DUP-001").canonicalTerm("eng").alternatives(List.of("engineer")).version(1).build()
        ))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate synonym ruleId");

        // Self-referential alternative (after normalization)
        assertThatThrownBy(() -> synonymDictionary.loadRules(List.of(
                SynonymRule.builder().ruleId("SYN-SELF-001").canonicalTerm("Software Engineer").alternatives(List.of("  software   engineer ")).version(1).build()
        ))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Self-referential");

        // Blank term
        assertThatThrownBy(() -> synonymDictionary.loadRules(List.of(
                SynonymRule.builder().ruleId("SYN-BLANK-001").canonicalTerm("   ").alternatives(List.of("developer")).version(1).build()
        ))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Blank term");

        // Prohibited OpenSearch DSL marker
        assertThatThrownBy(() -> synonymDictionary.loadRules(List.of(
                SynonymRule.builder().ruleId("SYN-DSL-001").canonicalTerm("java").alternatives(List.of("{\"match_all\":{}}")).version(1).build()
        ))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Prohibited DSL marker");
    }

    @Test
    @DisplayName("6. Typographical recovery corrects eligible misspellings while preserving exact matches")
    void testTypoRecoveryEligibleTermsAndExactPreservation() {
        // Misspelled 'kubernets' (missing 'e', distance 1) and 'opensaerch' (transposition 'ae' -> 'ea', distance 1)
        NormalizedSearchQuery typoQuery = normalizer.normalize("kubernets opensaerch");
        InterpretedSearchQuery interpreted = interpreter.interpret(typoQuery, List.of(SearchEntityType.JOB));

        assertThat(interpreted.getOutcome()).isEqualTo(QueryInterpretationOutcome.TYPO_RECOVERED);
        assertThat(interpreted.getTypoRecoveryCandidates()).hasSize(2);
        assertThat(interpreted.getTypoRecoveryCandidates().get(0).getOriginalToken()).isEqualTo("kubernets");
        assertThat(interpreted.getTypoRecoveryCandidates().get(0).getRecoveredTerm()).isEqualTo("kubernetes");
        assertThat(interpreted.getTypoRecoveryCandidates().get(1).getOriginalToken()).isEqualTo("opensaerch");
        assertThat(interpreted.getTypoRecoveryCandidates().get(1).getRecoveredTerm()).isEqualTo("opensearch");

        // Exact valid spelling 'kubernetes opensearch' produces zero typo candidates
        NormalizedSearchQuery exactQuery = normalizer.normalize("kubernetes opensearch");
        InterpretedSearchQuery exactInterpreted = interpreter.interpret(exactQuery, List.of(SearchEntityType.JOB));
        assertThat(exactInterpreted.getTypoRecoveryCandidates()).isEmpty();
        assertThat(exactInterpreted.getOutcome()).isEqualTo(QueryInterpretationOutcome.ORIGINAL_ONLY);
    }

    @Test
    @DisplayName("7. Short ambiguous tokens (c, go, java, sql, hr, ui, qa) and technical symbols (c++, c#, .net) are strictly protected from typo rewriting")
    void testShortAndTechnicalTokenProtection() {
        NormalizedSearchQuery shortAndTechQuery = normalizer.normalize("c go java sql hr ui qa c++ c# .net");
        InterpretedSearchQuery interpreted = interpreter.interpret(shortAndTechQuery, List.of(SearchEntityType.JOB));

        assertThat(interpreted.getTypoRecoveryCandidates()).isEmpty();
        assertThat(interpreted.getFuzzyEligibleTokens()).isEmpty();
        assertThat(interpreted.getOutcome()).isEqualTo(QueryInterpretationOutcome.ORIGINAL_ONLY);
    }

    @Test
    @DisplayName("8. OpenSearchMultiFieldQueryBuilder combines original query (1.0x), synonym alternatives (0.75x), and typo candidates (0.60x) under identical tenant/visibility filters")
    void testQueryBuilderCombinesOriginalSynonymsAndTyposWithTenantIsolation() {
        NormalizedSearchQuery norm = normalizer.normalize("resume kubernets");
        InterpretedSearchQuery interpreted = interpreter.interpret(norm, List.of(SearchEntityType.DOCUMENT));

        assertThat(interpreted.getOutcome()).isEqualTo(QueryInterpretationOutcome.SYNONYM_AND_TYPO_EXPANDED);
        assertThat(interpreted.getSynonymAlternatives()).contains("cv kubernets", "curriculum vitae kubernets");
        assertThat(interpreted.getTypoRecoveryCandidates()).hasSize(1);
        assertThat(interpreted.getTypoRecoveryCandidates().getFirst().getRecoveredQueryPhrase())
                .isEqualTo("resume kubernetes");

        SearchPrincipal recruiterTenant88 = SearchPrincipal.of(500L, "rec@t88.com", "RECRUITER", 88L);
        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-m21-combo")
                .sanitizedQuery(norm.getCanonicalDisplayQuery())
                .normalizedQuery(norm)
                .interpretedQuery(interpreted)
                .entityTypes(List.of(SearchEntityType.DOCUMENT))
                .effectiveTenantId(88L)
                .principal(recruiterTenant88)
                .page(0)
                .size(10)
                .build();

        SearchRequest osRequest = queryBuilder.buildSearchRequest(SearchEntityType.DOCUMENT, criteria);
        BoolQuery rootBool = osRequest.query().bool();

        // Mandatory tenant isolation filter (companyId = 88) sits on rootBool.filter, governing all lexical clauses
        boolean hasTenant88Filter = rootBool.filter().stream()
                .anyMatch(q -> q.isTerm()
                        && "companyId".equals(q.term().field())
                        && "88".equals(q.term().value().stringValue()));
        assertThat(hasTenant88Filter).isTrue();

        List<Query> lexicalShoulds = rootBool.must().getFirst().bool().should();

        // Verify original multi_match clause exists with query 'resume kubernets'
        boolean hasOriginalClause = lexicalShoulds.stream()
                .anyMatch(q -> q.isMultiMatch()
                        && "resume kubernets".equals(q.multiMatch().query())
                        && q.multiMatch().boost() == null);
        assertThat(hasOriginalClause).isTrue();

        // Verify synonym multi_match clause exists with SYNONYM_ALTERNATIVE_BOOST (0.75f)
        boolean hasSynonymClause = lexicalShoulds.stream()
                .anyMatch(q -> q.isMultiMatch()
                        && "cv kubernets".equals(q.multiMatch().query())
                        && Float.valueOf(OpenSearchMultiFieldQueryBuilder.SYNONYM_ALTERNATIVE_BOOST).equals(q.multiMatch().boost()));
        assertThat(hasSynonymClause).isTrue();

        // Verify typo recovery multi_match clause exists with TYPO_RECOVERY_BOOST (0.60f)
        boolean hasTypoClause = lexicalShoulds.stream()
                .anyMatch(q -> q.isMultiMatch()
                        && "resume kubernetes".equals(q.multiMatch().query())
                        && Float.valueOf(OpenSearchMultiFieldQueryBuilder.TYPO_RECOVERY_BOOST).equals(q.multiMatch().boost()));
        assertThat(hasTypoClause).isTrue();
    }
}
