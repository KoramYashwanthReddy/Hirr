package com.hyrrapp.search.autocomplete;

import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.SearchQueryNormalizer;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.RecruitmentDocumentSearchProjectionRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchAutocompleteEngineTest {

    @Mock
    private JobSearchProjectionRepository jobRepository;
    @Mock
    private CompanySearchProjectionRepository companyRepository;
    @Mock
    private CandidateSearchProjectionRepository candidateRepository;
    @Mock
    private RecruitmentDocumentSearchProjectionRepository documentRepository;
    @Mock
    private ObjectProvider<org.opensearch.client.opensearch.OpenSearchClient> openSearchClientProvider;

    private SearchQueryNormalizer normalizer;
    private SearchAutocompleteProperties properties;
    private SearchAutocompleteEngine engine;

    private SearchPrincipal recruiterPrincipal;
    private SearchPrincipal candidatePrincipal;
    private SearchPrincipal anonymousPrincipal;

    @BeforeEach
    void setUp() {
        normalizer = new DefaultSearchQueryNormalizer();
        properties = new SearchAutocompleteProperties();
        properties.setMinQueryLength(2);
        properties.setMaxQueryLength(100);
        properties.setDefaultLimit(10);
        properties.setMaxLimit(25);
        properties.setCacheEnabled(false);

        lenient().when(openSearchClientProvider.getIfAvailable()).thenReturn(null);

        engine = new SearchAutocompleteEngine(
                normalizer,
                null, // aliasResolver
                null, // fieldCatalog
                null, // openSearchProperties
                openSearchClientProvider,
                jobRepository,
                companyRepository,
                candidateRepository,
                documentRepository,
                properties
        );

        recruiterPrincipal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 10L);
        candidatePrincipal = SearchPrincipal.of(202L, "candidate@test.com", "CANDIDATE", null);
        anonymousPrincipal = SearchPrincipal.of(303L, "anonymousUser", "ANONYMOUS", null);
    }

    @Test
    @DisplayName("Empty or blank query returns empty suggestions immediately without repository lookups")
    void emptyOrBlankQueryReturnsEmpty() {
        AutocompleteResponse response = engine.autocomplete("   ", null, 10, recruiterPrincipal);

        assertThat(response.getSuggestions()).isEmpty();
        assertThat(response.getTotalSuggestions()).isZero();
        assertThat(response.getQuery()).isEqualTo("   ");
        assertThat(response.getNormalizedQuery()).isEmpty();

        verifyNoInteractions(jobRepository, companyRepository, candidateRepository, documentRepository);
    }

    @Test
    @DisplayName("Query shorter than minQueryLength returns empty suggestions immediately")
    void queryShorterThanMinLengthReturnsEmpty() {
        AutocompleteResponse response = engine.autocomplete("a", null, 10, recruiterPrincipal);

        assertThat(response.getSuggestions()).isEmpty();
        assertThat(response.getTotalSuggestions()).isZero();
        assertThat(response.getNormalizedQuery()).isEqualTo("a");

        verifyNoInteractions(jobRepository, companyRepository, candidateRepository, documentRepository);
    }

    @Test
    @DisplayName("Query exceeding maxQueryLength throws SearchRequestValidationException")
    void queryExceedingMaxLengthThrowsValidationException() {
        String longQuery = "a".repeat(101);

        assertThatThrownBy(() -> engine.autocomplete(longQuery, null, 10, recruiterPrincipal))
                .isInstanceOf(SearchRequestValidationException.class)
                .hasMessageContaining("exceeds maximum allowed");
    }

    @Test
    @DisplayName("Limit less than 1 or exceeding maxLimit throws SearchRequestValidationException")
    void invalidLimitThrowsValidationException() {
        assertThatThrownBy(() -> engine.autocomplete("software", null, 0, recruiterPrincipal))
                .isInstanceOf(SearchRequestValidationException.class)
                .hasMessageContaining("limit");

        assertThatThrownBy(() -> engine.autocomplete("software", null, 26, recruiterPrincipal))
                .isInstanceOf(SearchRequestValidationException.class)
                .hasMessageContaining("limit");
    }

    @Test
    @DisplayName("Invalid domain throws SearchRequestValidationException")
    void invalidDomainThrowsValidationException() {
        assertThatThrownBy(() -> engine.autocomplete("software", "unsupported_domain", 10, recruiterPrincipal))
                .isInstanceOf(SearchRequestValidationException.class)
                .hasMessageContaining("Unsupported domain");
    }

    @Test
    @DisplayName("Explicit candidate domain by unauthorized principal throws AccessDeniedException")
    void explicitCandidateDomainUnauthorizedThrowsAccessDenied() {
        assertThatThrownBy(() -> engine.autocomplete("jane", "candidate", 10, candidatePrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Recruiter, company admin, or administrator authorization required");

        assertThatThrownBy(() -> engine.autocomplete("jane", "candidate", 10, anonymousPrincipal))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Exact prefix match yields EXACT_PREFIX match type and top rank")
    void exactPrefixMatchRankedTop() {
        JobSearchProjection job1 = JobSearchProjection.builder()
                .id(1L)
                .title("Software Engineer")
                .companyName("Engineering Corp")
                .status("ACTIVE")
                .build();

        JobSearchProjection job2 = JobSearchProjection.builder()
                .id(2L)
                .title("Lead Software Architect")
                .companyName("Engineering Corp")
                .status("ACTIVE")
                .build();

        when(jobRepository.findByStatus("ACTIVE")).thenReturn(List.of(job2, job1));

        AutocompleteResponse response = engine.autocomplete("soft", "job", 10, anonymousPrincipal);

        assertThat(response.getSuggestions()).hasSize(2);
        AutocompleteSuggestionDto first = response.getSuggestions().get(0);
        AutocompleteSuggestionDto second = response.getSuggestions().get(1);

        assertThat(first.getLabel()).isEqualTo("Software Engineer");
        assertThat(first.getMatchType()).isEqualTo(SuggestionMatchType.EXACT_PREFIX);

        assertThat(second.getLabel()).isEqualTo("Lead Software Architect");
        assertThat(second.getMatchType()).isEqualTo(SuggestionMatchType.TOKEN_PREFIX);
    }

    @Test
    @DisplayName("Token prefix and partial match are classified correctly")
    void tokenPrefixAndPartialMatchClassified() {
        JobSearchProjection job = JobSearchProjection.builder()
                .id(1L)
                .title("Senior Java Developer")
                .companyName("Platform Engineering")
                .status("ACTIVE")
                .build();

        when(jobRepository.findByStatus("ACTIVE")).thenReturn(List.of(job));

        AutocompleteResponse response = engine.autocomplete("java", "job", 10, anonymousPrincipal);

        assertThat(response.getSuggestions()).hasSize(1);
        AutocompleteSuggestionDto suggestion = response.getSuggestions().get(0);
        assertThat(suggestion.getLabel()).isEqualTo("Senior Java Developer");
        assertThat(suggestion.getMatchType()).isEqualTo(SuggestionMatchType.TOKEN_PREFIX);
    }

    @Test
    @DisplayName("Partial substring match on secondary label receives PARTIAL_MATCH")
    void partialSubstringMatchOnSecondaryLabel() {
        JobSearchProjection job = JobSearchProjection.builder()
                .id(1L)
                .title("Backend Developer")
                .companyName("Platform Architecture")
                .status("ACTIVE")
                .build();

        when(jobRepository.findByStatus("ACTIVE")).thenReturn(List.of(job));

        AutocompleteResponse response = engine.autocomplete("arch", "job", 10, anonymousPrincipal);

        assertThat(response.getSuggestions()).hasSize(1);
        AutocompleteSuggestionDto suggestion = response.getSuggestions().get(0);
        assertThat(suggestion.getMatchType()).isEqualTo(SuggestionMatchType.PARTIAL_MATCH);
    }

    @Test
    @DisplayName("Cross-domain suggestion ordering respects domain priority when match types tie")
    void crossDomainTieBreakingRespectsDomainPriority() {
        JobSearchProjection job = JobSearchProjection.builder()
                .id(1L)
                .title("Acme Specialist")
                .status("ACTIVE")
                .build();

        CompanySearchProjection company = CompanySearchProjection.builder()
                .id(2L)
                .name("Acme Corporation")
                .status("ACTIVE")
                .build();

        when(jobRepository.findByStatus("ACTIVE")).thenReturn(List.of(job));
        when(companyRepository.findByStatus("ACTIVE")).thenReturn(List.of(company));

        AutocompleteResponse response = engine.autocomplete("acme", null, 10, anonymousPrincipal);

        assertThat(response.getSuggestions()).hasSize(2);
        // Both are EXACT_PREFIX; Job priority (1) comes before Company (2)
        assertThat(response.getSuggestions().get(0).getDomain()).isEqualTo("job");
        assertThat(response.getSuggestions().get(1).getDomain()).isEqualTo("company");
    }

    @Test
    @DisplayName("Multi-domain query by anonymous user silently omits candidate domain")
    void multiDomainAnonymousOmitsCandidate() {
        when(jobRepository.findByStatus("ACTIVE")).thenReturn(Collections.emptyList());
        when(companyRepository.findByStatus("ACTIVE")).thenReturn(Collections.emptyList());

        AutocompleteResponse response = engine.autocomplete("alice", null, 10, anonymousPrincipal);

        assertThat(response.getQueriedDomains()).containsExactlyInAnyOrder("job", "company");
        verifyNoInteractions(candidateRepository, documentRepository);
    }

    @Test
    @DisplayName("Document suggestions enforce tenant isolation by effectiveTenantId")
    void documentSuggestionsEnforceTenantIsolation() {
        RecruitmentDocumentSearchProjection matchingDoc = RecruitmentDocumentSearchProjection.builder()
                .id(101L)
                .title("Engineering Handbook")
                .documentCategory("POLICY")
                .companyId(10L)
                .isActive(true)
                .build();

        RecruitmentDocumentSearchProjection otherTenantDoc = RecruitmentDocumentSearchProjection.builder()
                .id(102L)
                .title("Other Handbook")
                .documentCategory("POLICY")
                .companyId(99L)
                .isActive(true)
                .build();

        when(jobRepository.findByStatus("ACTIVE")).thenReturn(Collections.emptyList());
        when(companyRepository.findByStatus("ACTIVE")).thenReturn(Collections.emptyList());
        when(candidateRepository.findAll()).thenReturn(Collections.emptyList());
        when(documentRepository.findByIsActiveTrue()).thenReturn(List.of(matchingDoc, otherTenantDoc));

        AutocompleteResponse response = engine.autocomplete("handbook", null, 10, recruiterPrincipal);

        assertThat(response.getSuggestions()).hasSize(1);
        AutocompleteSuggestionDto suggestion = response.getSuggestions().get(0);
        assertThat(suggestion.getDomain()).isEqualTo("document");
        assertThat(suggestion.getLabel()).isEqualTo("Engineering Handbook");
        assertThat(suggestion.getId()).isEqualTo("101");
    }

    @Test
    @DisplayName("In-memory caching returns cached results when enabled")
    void inMemoryCachingReturnsCachedResultsWhenEnabled() {
        properties.setCacheEnabled(true);
        properties.setCacheTtlSeconds(60);
        properties.setMaxCacheEntries(100);

        JobSearchProjection job = JobSearchProjection.builder()
                .id(1L)
                .title("Software Engineer")
                .status("ACTIVE")
                .build();

        when(jobRepository.findByStatus("ACTIVE")).thenReturn(List.of(job));

        AutocompleteResponse first = engine.autocomplete("soft", "job", 10, anonymousPrincipal);
        AutocompleteResponse second = engine.autocomplete("soft", "job", 10, anonymousPrincipal);

        assertThat(first.getSuggestions()).hasSize(1);
        assertThat(second.getSuggestions()).hasSize(1);
        assertThat(second.getSuggestions().get(0).getLabel()).isEqualTo("Software Engineer");

        // Repository should only be queried once due to caching
        verify(jobRepository, times(1)).findByStatus("ACTIVE");
    }

    @Test
    @DisplayName("Candidate suggestions DTO does not leak email or phone")
    void candidateSuggestionsDoNotLeakPii() {
        CandidateSearchProjection candidate = CandidateSearchProjection.builder()
                .id(1L)
                .fullName("Jane Doe")
                .headline("Senior Staff Engineer")
                .searchable(true)
                .build();

        when(candidateRepository.findAll()).thenReturn(List.of(candidate));

        AutocompleteResponse response = engine.autocomplete("jane", "candidate", 10, recruiterPrincipal);

        assertThat(response.getSuggestions()).hasSize(1);
        AutocompleteSuggestionDto dto = response.getSuggestions().get(0);
        assertThat(dto.getLabel()).isEqualTo("Jane Doe");
        assertThat(dto.getSecondaryLabel()).isEqualTo("Senior Staff Engineer");
        assertThat(dto.getNavigationPath()).isEqualTo("/candidates/1");

        // Verify DTO fields do not contain any unapproved fields
        assertThat(dto.toString()).doesNotContain("email");
        assertThat(dto.toString()).doesNotContain("phone");
    }
}
