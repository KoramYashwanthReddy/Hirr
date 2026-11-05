package com.hyrrapp.search.navigation;

import com.hyrrapp.search.api.SearchExecutionUnavailableException;
import com.hyrrapp.search.api.SearchFilterCriterion;
import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.api.UnifiedSearchRequestValidator;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CategoryResultDto;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.retrieval.OpenSearchHitResultMapper;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldQueryBuilder;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldRetrievalEngine;
import com.hyrrapp.search.retrieval.SearchIndexAliasResolver;
import com.hyrrapp.search.retrieval.SearchableFieldCatalog;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.SortOptions;
import org.opensearch.client.opensearch._types.SortOrder;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.aggregations.Buckets;
import org.opensearch.client.opensearch._types.aggregations.StringTermsAggregate;
import org.opensearch.client.opensearch._types.aggregations.StringTermsBucket;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.HitsMetadata;
import org.opensearch.client.opensearch.core.search.TotalHits;
import org.opensearch.client.opensearch.core.search.TotalHitsRelation;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Module 22 — Search Pagination, Sorting, Filtering, and Facets Unit Tests")
class SearchPaginationSortingFacetsTest {

    private UnifiedSearchRequestValidator validator;
    private OpenSearchMultiFieldQueryBuilder queryBuilder;
    private OpenSearchMultiFieldRetrievalEngine retrievalEngine;
    private DefaultSearchQueryNormalizer normalizer;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        SearchEntityRegistry entityRegistry = new SearchEntityRegistry();
        CanonicalIndexRegistry indexRegistry = new CanonicalIndexRegistry();
        SearchableFieldCatalog fieldCatalog = new SearchableFieldCatalog();
        SearchIndexAliasResolver aliasResolver = new SearchIndexAliasResolver(entityRegistry, indexRegistry);
        OpenSearchProperties openSearchProperties = new OpenSearchProperties();
        normalizer = new DefaultSearchQueryNormalizer();

        validator = new UnifiedSearchRequestValidator(entityRegistry);
        queryBuilder = new OpenSearchMultiFieldQueryBuilder(aliasResolver, fieldCatalog, openSearchProperties);

        ObjectProvider<OpenSearchClient> provider = mock(ObjectProvider.class);
        retrievalEngine = new OpenSearchMultiFieldRetrievalEngine(
                queryBuilder,
                new OpenSearchHitResultMapper(),
                openSearchProperties,
                provider
        );
    }

    @Test
    @DisplayName("1. Pagination validation enforces 0-based page, size bounds (1..50), and deep-pagination window <= 10,000")
    void testPaginationValidationAndDeepPaginationGuard() {
        // Default pagination (page=0, size=20)
        UnifiedSearchRequest defaultReq = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job"))
                .build();
        ValidatedSearchCriteria defaultCriteria = validator.validate(defaultReq, null);
        assertThat(defaultCriteria.getPage()).isZero();
        assertThat(defaultCriteria.getSize()).isEqualTo(20);

        // Maximum valid shallow/medium window: page=199, size=50 -> (199 + 1) * 50 = 10,000 (allowed)
        UnifiedSearchRequest maxWindowReq = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job"))
                .page(199)
                .size(50)
                .build();
        ValidatedSearchCriteria maxWindowCriteria = validator.validate(maxWindowReq, null);
        assertThat(maxWindowCriteria.getPage()).isEqualTo(199);
        assertThat(maxWindowCriteria.getSize()).isEqualTo(50);

        // Deep pagination exceeding 10,000 result window: page=200, size=50 -> (200 + 1) * 50 = 10,050 (rejected!)
        UnifiedSearchRequest deepPageReq = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job"))
                .page(200)
                .size(50)
                .build();
        assertThatThrownBy(() -> validator.validate(deepPageReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("page");
                    assertThat(vex.getFieldErrors().get("page")).contains("10000");
                });

        // Zero page size rejected
        UnifiedSearchRequest zeroSizeReq = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job"))
                .page(0)
                .size(0)
                .build();
        assertThatThrownBy(() -> validator.validate(zeroSizeReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> assertThat(((SearchRequestValidationException) ex).getFieldErrors()).containsKey("size"));
    }

    @Test
    @DisplayName("2. Sorting allowlist validates entity compatibility and attaches deterministic tie-breaker (id ASC)")
    void testSortingAllowlistAndDeterministicTieBreaking() {
        // Valid JOB sort by salary_desc
        UnifiedSearchRequest jobSalarySortReq = UnifiedSearchRequest.builder()
                .query("engineer")
                .entityTypes(List.of("job"))
                .sort("salary_desc")
                .build();
        ValidatedSearchCriteria jobCriteria = validator.validate(jobSalarySortReq, null);
        assertThat(jobCriteria.getSort()).isEqualTo("salary_desc");
        assertThat(jobCriteria.getSortOption().getOpenSearchFieldPath()).isEqualTo("attributes.salaryMax");
        assertThat(jobCriteria.getSortOption().getDirection()).isEqualTo("DESC");

        SearchRequest osReq = queryBuilder.buildSearchRequest(SearchEntityType.JOB, jobCriteria);
        List<SortOptions> sorts = osReq.sort();
        assertThat(sorts).hasSize(2);
        assertThat(sorts.get(0).isField()).isTrue();
        assertThat(sorts.get(0).field().field()).isEqualTo("attributes.salaryMax");
        assertThat(sorts.get(0).field().order()).isEqualTo(SortOrder.Desc);
        // Tie-breaker: id ASC
        assertThat(sorts.get(1).isField()).isTrue();
        assertThat(sorts.get(1).field().field()).isEqualTo("id");
        assertThat(sorts.get(1).field().order()).isEqualTo(SortOrder.Asc);

        // Reject salary_desc when requesting COMPANY (entity-incompatible sort)
        UnifiedSearchRequest companySalarySortReq = UnifiedSearchRequest.builder()
                .query("cloud")
                .entityTypes(List.of("company"))
                .sort("salary_desc")
                .build();
        assertThatThrownBy(() -> validator.validate(companySalarySortReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> assertThat(((SearchRequestValidationException) ex).getFieldErrors()).containsKey("sort"));

        // Reject unknown or multi-field sort key
        UnifiedSearchRequest unknownSortReq = UnifiedSearchRequest.builder()
                .query("cloud")
                .entityTypes(List.of("job"))
                .sort("salary_desc,id_desc")
                .build();
        assertThatThrownBy(() -> validator.validate(unknownSortReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> assertThat(((SearchRequestValidationException) ex).getFieldErrors()).containsKey("sort"));
    }

    @Test
    @DisplayName("3. Structured filters validate operators (EQ, IN, GTE, LTE), value types, and reversed salary ranges")
    void testStructuredFilterValidationAndQueryConstruction() {
        UnifiedSearchRequest validFilterReq = UnifiedSearchRequest.builder()
                .query("developer")
                .entityTypes(List.of("job"))
                .filters(List.of(
                        SearchFilterCriterion.builder()
                                .field("workMode")
                                .operator("IN")
                                .value(List.of("REMOTE", "HYBRID"))
                                .build(),
                        SearchFilterCriterion.builder()
                                .field("salaryMin")
                                .operator("GTE")
                                .value(150000)
                                .build(),
                        SearchFilterCriterion.builder()
                                .field("salaryMax")
                                .operator("LTE")
                                .value(300000)
                                .build(),
                        SearchFilterCriterion.builder()
                                .field("easyApply")
                                .operator("EQ")
                                .value(true)
                                .build()
                ))
                .build();

        ValidatedSearchCriteria criteria = validator.validate(validFilterReq, null);
        SearchRequest osReq = queryBuilder.buildSearchRequest(SearchEntityType.JOB, criteria);

        // 3 mandatory filters (entityType=JOB, visibility=PUBLIC, status=active) + 4 structured user filters = 7
        assertThat(osReq.query().bool().filter()).hasSize(7);
        boolean hasTermsWorkMode = osReq.query().bool().filter().stream()
                .anyMatch(q -> q.isTerms() && "attributes.workMode".equals(q.terms().field()));
        assertThat(hasTermsWorkMode).isTrue();

        // Reject GTE operator on boolean field easyApply
        UnifiedSearchRequest invalidOpForFieldReq = UnifiedSearchRequest.builder()
                .query("developer")
                .entityTypes(List.of("job"))
                .filters(List.of(
                        SearchFilterCriterion.builder().field("easyApply").operator("GTE").value(true).build()
                ))
                .build();
        assertThatThrownBy(() -> validator.validate(invalidOpForFieldReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> assertThat(((SearchRequestValidationException) ex).getFieldErrors())
                        .containsKey("filters.easyApply.operator"));

        // Reject reversed salary range (salaryMin > salaryMax)
        UnifiedSearchRequest reversedSalaryReq = UnifiedSearchRequest.builder()
                .query("developer")
                .entityTypes(List.of("job"))
                .filters(List.of(
                        SearchFilterCriterion.builder().field("salaryMin").operator("GTE").value(400000).build(),
                        SearchFilterCriterion.builder().field("salaryMax").operator("LTE").value(200000).build()
                ))
                .build();
        assertThatThrownBy(() -> validator.validate(reversedSalaryReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> assertThat(((SearchRequestValidationException) ex).getFieldErrors())
                        .containsKey("filters.salaryMin"));
    }

    @Test
    @DisplayName("4. Facet validation rejects unapproved/sensitive facets and OpenSearch retrieval extracts bounded buckets or fails safely on missing aggregations")
    @SuppressWarnings("unchecked")
    void testFacetValidationAndOpenSearchExtraction() throws Exception {
        // 1. Reject unapproved/sensitive facet 'ownerId'
        UnifiedSearchRequest sensitiveFacetReq = UnifiedSearchRequest.builder()
                .query("resume")
                .entityTypes(List.of("job"))
                .facets(List.of("workMode", "ownerId"))
                .build();
        assertThatThrownBy(() -> validator.validate(sensitiveFacetReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> assertThat(((SearchRequestValidationException) ex).getFieldErrors())
                        .containsKey("facets.ownerId"));

        // 2. Valid DOCUMENT facet request with tenant isolation (companyId=77)
        SearchPrincipal recruiter77 = SearchPrincipal.of(301L, "rec@t77.com", "RECRUITER", 77L);
        UnifiedSearchRequest docFacetReq = UnifiedSearchRequest.builder()
                .query("resume")
                .entityTypes(List.of("document"))
                .facets(List.of("documentCategory", "verificationStatus"))
                .build();
        ValidatedSearchCriteria docCriteria = validator.validate(docFacetReq, recruiter77);

        SearchRequest osDocReq = queryBuilder.buildSearchRequest(SearchEntityType.DOCUMENT, docCriteria);
        assertThat(osDocReq.aggregations()).containsOnlyKeys("documentCategory", "verificationStatus");
        assertThat(osDocReq.aggregations().get("documentCategory").terms().field())
                .isEqualTo("attributes.documentCategory");
        assertThat(osDocReq.aggregations().get("documentCategory").terms().size()).isEqualTo(10);

        // Verify mandatory companyId=77 filter governs the entire query and its aggregations
        boolean hasTenant77Filter = osDocReq.query().bool().filter().stream()
                .anyMatch(q -> q.isTerm() && "companyId".equals(q.term().field())
                        && "77".equals(q.term().value().stringValue()));
        assertThat(hasTenant77Filter).isTrue();

        // 3. Mock OpenSearchClient returning valid hits + terms aggregations
        OpenSearchClient mockClient = mock(OpenSearchClient.class);
        retrievalEngine.setClientOverride(mockClient);

        Aggregate docCategoryAgg = Aggregate.of(a -> a.sterms(StringTermsAggregate.of(st -> st
                .docCountErrorUpperBound(0L)
                .sumOtherDocCount(0L)
                .buckets(Buckets.of(b -> b.array(List.of(
                        StringTermsBucket.of(tb -> tb.key("resume").docCount(12L)),
                        StringTermsBucket.of(tb -> tb.key("offer_letter").docCount(3L))
                ))))
        )));
        Aggregate verStatusAgg = Aggregate.of(a -> a.sterms(StringTermsAggregate.of(st -> st
                .docCountErrorUpperBound(0L)
                .sumOtherDocCount(0L)
                .buckets(Buckets.of(b -> b.array(List.of(
                        StringTermsBucket.of(tb -> tb.key("verified").docCount(15L))
                ))))
        )));

        SearchResponse<SearchDocumentEnvelope> validOsResponse = SearchResponse.searchResponseOf(sr -> sr
                .took(4L)
                .timedOut(false)
                .shards(sh -> sh.total(1).successful(1).skipped(0).failed(0))
                .hits(HitsMetadata.of(hm -> hm
                        .total(TotalHits.of(th -> th.value(15L).relation(TotalHitsRelation.Eq)))
                        .hits(List.of())
                ))
                .aggregations(Map.of(
                        "documentCategory", docCategoryAgg,
                        "verificationStatus", verStatusAgg
                ))
        );

        when(mockClient.search(any(SearchRequest.class), eq(SearchDocumentEnvelope.class)))
                .thenReturn(validOsResponse);

        CategoryResultDto resultDto = retrievalEngine.retrieveDomain(SearchEntityType.DOCUMENT, docCriteria);
        assertThat(resultDto.getTotal()).isEqualTo(15L);
        assertThat(resultDto.getCountExact()).isTrue();
        assertThat(resultDto.getFacets()).containsOnlyKeys("documentCategory", "verificationStatus");
        assertThat(resultDto.getFacets().get("documentCategory").getBuckets()).hasSize(2);
        assertThat(resultDto.getFacets().get("documentCategory").getBuckets().get(0).getKey()).isEqualTo("RESUME");
        assertThat(resultDto.getFacets().get("documentCategory").getBuckets().get(0).getCount()).isEqualTo(12L);

        // 4. Verify missing/failed aggregation in OpenSearch response throws SearchExecutionUnavailableException (never silent empty facet)
        SearchResponse<SearchDocumentEnvelope> missingAggResponse = SearchResponse.searchResponseOf(sr -> sr
                .took(4L)
                .timedOut(false)
                .shards(sh -> sh.total(1).successful(1).skipped(0).failed(0))
                .hits(HitsMetadata.of(hm -> hm
                        .total(TotalHits.of(th -> th.value(15L).relation(TotalHitsRelation.Eq)))
                        .hits(List.of())
                ))
        );
        when(mockClient.search(any(SearchRequest.class), eq(SearchDocumentEnvelope.class)))
                .thenReturn(missingAggResponse);

        assertThatThrownBy(() -> retrievalEngine.retrieveDomain(SearchEntityType.DOCUMENT, docCriteria))
                .isInstanceOf(SearchExecutionUnavailableException.class)
                .hasMessageContaining("Facet");
    }
}
