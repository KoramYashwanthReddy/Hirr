package com.hyrrapp.search.retrieval;

import com.hyrrapp.search.api.SearchExecutionUnavailableException;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.CategoryResultDto;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.opensearch.client.opensearch.core.search.HitsMetadata;
import org.opensearch.client.opensearch.core.search.TotalHits;
import org.opensearch.client.opensearch.core.search.TotalHitsRelation;
import org.springframework.beans.factory.ObjectProvider;

import java.net.SocketTimeoutException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Module 20 — OpenSearchHitResultMapper & RetrievalEngine Unit Tests")
class OpenSearchHitResultMapperAndEngineTest {

    private OpenSearchHitResultMapper hitMapper;
    private OpenSearchMultiFieldQueryBuilder queryBuilder;
    private OpenSearchProperties openSearchProperties;
    private OpenSearchClient mockClient;
    private OpenSearchMultiFieldRetrievalEngine retrievalEngine;
    private DefaultSearchQueryNormalizer normalizer;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        hitMapper = new OpenSearchHitResultMapper();
        SearchEntityRegistry entityRegistry = new SearchEntityRegistry();
        CanonicalIndexRegistry indexRegistry = new CanonicalIndexRegistry();
        SearchableFieldCatalog fieldCatalog = new SearchableFieldCatalog();
        SearchIndexAliasResolver aliasResolver = new SearchIndexAliasResolver(entityRegistry, indexRegistry);
        openSearchProperties = new OpenSearchProperties();
        openSearchProperties.setEnabled(true);
        queryBuilder = new OpenSearchMultiFieldQueryBuilder(aliasResolver, fieldCatalog, openSearchProperties);
        mockClient = mock(OpenSearchClient.class);

        ObjectProvider<OpenSearchClient> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mockClient);

        retrievalEngine = new OpenSearchMultiFieldRetrievalEngine(queryBuilder, hitMapper, openSearchProperties, provider);
        normalizer = new DefaultSearchQueryNormalizer();
    }

    @Test
    @DisplayName("1. OpenSearchHitResultMapper safely maps Job, Company, Candidate, and Document hits and enforces secondary privacy/tenant guards")
    void testHitMapperMapsApprovedFieldsAndFiltersIneligibleHits() {
        // 1. Job Hit
        SearchDocumentEnvelope jobEnv = SearchDocumentEnvelope.builder()
                .id("job:101")
                .entityType(SearchEntityType.JOB)
                .sourceId(101L)
                .companyId(10L)
                .title("Senior OpenSearch Architect")
                .visibility(SearchVisibility.PUBLIC)
                .sourceUpdatedAt(LocalDateTime.now())
                .attributes(Map.of(
                        "companyName", "Apex Cloud",
                        "location", "Bengaluru",
                        "workMode", "REMOTE",
                        "skills", List.of("Java", "OpenSearch", "C++"),
                        "salaryMin", 200000,
                        "salaryMax", 300000
                ))
                .build();
        Hit<SearchDocumentEnvelope> jobHit = Hit.of(h -> h.index("hirrapp_jobs_v1").id("job:101").score(8.5).source(jobEnv));

        List<JobSearchResultDto> jobDtos = hitMapper.mapJobHits(List.of(jobHit));
        assertThat(jobDtos).hasSize(1);
        assertThat(jobDtos.getFirst().getId()).isEqualTo(101L);
        assertThat(jobDtos.getFirst().getTitle()).isEqualTo("Senior OpenSearch Architect");
        assertThat(jobDtos.getFirst().getSkills()).containsExactly("Java", "OpenSearch", "C++");

        // 2. Candidate Hits: 1 public searchable + 1 private non-searchable (must be filtered out!)
        SearchDocumentEnvelope publicCand = SearchDocumentEnvelope.builder()
                .id("candidate:201")
                .entityType(SearchEntityType.CANDIDATE)
                .sourceId(201L)
                .title("Ananya Sharma")
                .visibility(SearchVisibility.PUBLIC)
                .attributes(Map.of("userId", 201L, "headline", "Staff Engineer", "searchable", true, "publicProfile", true))
                .build();
        SearchDocumentEnvelope privateCand = SearchDocumentEnvelope.builder()
                .id("candidate:202")
                .entityType(SearchEntityType.CANDIDATE)
                .sourceId(202L)
                .title("Hidden Candidate")
                .visibility(SearchVisibility.PUBLIC)
                .attributes(Map.of("userId", 202L, "headline", "Hidden", "searchable", false, "publicProfile", false))
                .build();

        List<CandidateSearchResultDto> candDtos = hitMapper.mapCandidateHits(List.of(
                Hit.of(h -> h.index("hirrapp_candidates_v1").id("candidate:201").score(7.0).source(publicCand)),
                Hit.of(h -> h.index("hirrapp_candidates_v1").id("candidate:202").score(6.0).source(privateCand))
        ));
        assertThat(candDtos).hasSize(1);
        assertThat(candDtos.getFirst().getFullName()).isEqualTo("Ananya Sharma");

        // 3. Document Hits: tenant 10 document + cross-tenant 99 document (cross-tenant must be filtered out!)
        SearchDocumentEnvelope tenant10Doc = SearchDocumentEnvelope.builder()
                .id("document:301")
                .entityType(SearchEntityType.DOCUMENT)
                .sourceId(301L)
                .companyId(10L)
                .title("Architecture Whitepaper")
                .visibility(SearchVisibility.COMPANY_INTERNAL)
                .attributes(Map.of("documentCategory", "RESUME", "originalFilename", "arch.pdf", "isActive", true))
                .build();
        SearchDocumentEnvelope tenant99Doc = SearchDocumentEnvelope.builder()
                .id("document:302")
                .entityType(SearchEntityType.DOCUMENT)
                .sourceId(302L)
                .companyId(99L)
                .title("Other Tenant Secret")
                .visibility(SearchVisibility.COMPANY_INTERNAL)
                .attributes(Map.of("documentCategory", "RESUME", "originalFilename", "secret.pdf", "isActive", true))
                .build();

        List<DocumentSearchResultDto> docDtos = hitMapper.mapDocumentHits(List.of(
                Hit.of(h -> h.index("hirrapp_documents_v1").id("document:301").score(5.5).source(tenant10Doc)),
                Hit.of(h -> h.index("hirrapp_documents_v1").id("document:302").score(5.0).source(tenant99Doc))
        ), 10L);
        assertThat(docDtos).hasSize(1);
        assertThat(docDtos.getFirst().getId()).isEqualTo(301L);
        assertThat(docDtos.getFirst().getCompanyId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("2. OpenSearchMultiFieldRetrievalEngine distinguishes empty successful results from timeouts and transport errors")
    @SuppressWarnings("unchecked")
    void testRetrievalEngineDistinguishesEmptyResultsFromExecutionFailures() throws Exception {
        NormalizedSearchQuery norm = normalizer.normalize("NonExistentSkillXYZ");
        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-empty-res")
                .sanitizedQuery(norm.getCanonicalDisplayQuery())
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.COMPANY))
                .page(0)
                .size(10)
                .build();

        // Case A: Successful query with 0 matches -> returns accurate empty CategoryResultDto (total=0)
        SearchResponse<SearchDocumentEnvelope> emptyResponse = mock(SearchResponse.class);
        HitsMetadata<SearchDocumentEnvelope> emptyHitsMeta = HitsMetadata.of(hm -> hm
                .total(TotalHits.of(th -> th.value(0L).relation(TotalHitsRelation.Eq)))
                .hits(List.of())
        );
        when(emptyResponse.timedOut()).thenReturn(false);
        when(emptyResponse.hits()).thenReturn(emptyHitsMeta);
        when(mockClient.search(any(SearchRequest.class), eq(SearchDocumentEnvelope.class))).thenReturn(emptyResponse);

        CategoryResultDto emptyResult = retrievalEngine.retrieveDomain(SearchEntityType.COMPANY, criteria);
        assertThat(emptyResult.getTotal()).isZero();
        assertThat(emptyResult.getItems()).isEmpty();

        // Case B: OpenSearch reports timedOut=true -> throws SearchExecutionUnavailableException (never fabricates empty result)
        SearchResponse<SearchDocumentEnvelope> timedOutResponse = mock(SearchResponse.class);
        when(timedOutResponse.timedOut()).thenReturn(true);
        when(timedOutResponse.hits()).thenReturn(emptyHitsMeta);
        when(mockClient.search(any(SearchRequest.class), eq(SearchDocumentEnvelope.class))).thenReturn(timedOutResponse);

        assertThatThrownBy(() -> retrievalEngine.retrieveDomain(SearchEntityType.COMPANY, criteria))
                .isInstanceOf(SearchExecutionUnavailableException.class)
                .hasMessageContaining("timed out");

        // Case C: SocketTimeoutException during transport -> throws SearchExecutionUnavailableException
        Mockito.reset(mockClient);
        when(mockClient.search(any(SearchRequest.class), eq(SearchDocumentEnvelope.class)))
                .thenThrow(new SocketTimeoutException("Read timed out"));

        assertThatThrownBy(() -> retrievalEngine.retrieveDomain(SearchEntityType.COMPANY, criteria))
                .isInstanceOf(SearchExecutionUnavailableException.class)
                .hasMessageContaining("timed out");
    }
}

