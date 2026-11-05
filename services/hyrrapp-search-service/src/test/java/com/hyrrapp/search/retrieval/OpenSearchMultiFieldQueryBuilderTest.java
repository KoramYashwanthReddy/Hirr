package com.hyrrapp.search.retrieval;

import com.hyrrapp.search.api.SearchExecutionUnavailableException;
import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.index.multitenant.IndexLifecycleState;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch._types.query_dsl.BoolQuery;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 20 — OpenSearchMultiFieldQueryBuilder & Alias Resolver Unit Tests")
class OpenSearchMultiFieldQueryBuilderTest {

    private SearchEntityRegistry entityRegistry;
    private CanonicalIndexRegistry indexRegistry;
    private SearchableFieldCatalog fieldCatalog;
    private SearchIndexAliasResolver aliasResolver;
    private OpenSearchProperties openSearchProperties;
    private DefaultSearchQueryNormalizer queryNormalizer;
    private OpenSearchMultiFieldQueryBuilder queryBuilder;

    @BeforeEach
    void setUp() {
        entityRegistry = new SearchEntityRegistry();
        indexRegistry = new CanonicalIndexRegistry();
        fieldCatalog = new SearchableFieldCatalog();
        aliasResolver = new SearchIndexAliasResolver(entityRegistry, indexRegistry);
        openSearchProperties = new OpenSearchProperties();
        openSearchProperties.setSocketTimeoutMs(4500);
        queryNormalizer = new DefaultSearchQueryNormalizer();
        queryBuilder = new OpenSearchMultiFieldQueryBuilder(aliasResolver, fieldCatalog, openSearchProperties);
    }

    @Test
    @DisplayName("1. SearchableFieldCatalog defines approved searchable fields and excludes sensitive fields from _source includes")
    void testSearchableFieldCatalogDefinitions() {
        for (SearchEntityType type : List.of(SearchEntityType.JOB, SearchEntityType.CANDIDATE, SearchEntityType.COMPANY, SearchEntityType.DOCUMENT)) {
            assertThat(fieldCatalog.isSupportedForRetrieval(type)).isTrue();
            assertThat(fieldCatalog.getSearchableFields(type)).isNotEmpty();
            assertThat(fieldCatalog.getAnalyzedTextFields(type)).isNotEmpty();
            assertThat(fieldCatalog.getKeywordAndRawFields(type)).isNotEmpty();
            assertThat(fieldCatalog.getSourceIncludes(type)).isNotEmpty();
        }

        // Verify sensitive DOCUMENT fields (fileChecksum, ownerId) are never included in _source projection
        List<String> docIncludes = fieldCatalog.getSourceIncludes(SearchEntityType.DOCUMENT);
        assertThat(docIncludes).doesNotContain("attributes.fileChecksum", "attributes.ownerId");
    }

    @Test
    @DisplayName("2. SearchIndexAliasResolver resolves canonical read aliases and rejects RETIRED, FAILED, or unprovisioned content domains")
    void testAliasResolverLifecycleAndDomainEnforcement() {
        assertThat(aliasResolver.resolveReadAlias(SearchEntityType.JOB)).isEqualTo("hirrapp_jobs_read");
        assertThat(aliasResolver.resolveReadAlias(SearchEntityType.CANDIDATE)).isEqualTo("hirrapp_candidates_read");
        assertThat(aliasResolver.resolveReadAlias(SearchEntityType.COMPANY)).isEqualTo("hirrapp_companies_read");
        assertThat(aliasResolver.resolveReadAlias(SearchEntityType.DOCUMENT)).isEqualTo("hirrapp_documents_read");

        // Unprovisioned RECRUITMENT_CONTENT ('content') throws SearchExecutionUnavailableException
        assertThatThrownBy(() -> aliasResolver.resolveReadAlias(SearchEntityType.RECRUITMENT_CONTENT))
                .isInstanceOf(SearchExecutionUnavailableException.class)
                .hasMessageContaining("content");

        // Transition JOB to FAILED -> rejected
        indexRegistry.updateLifecycleState(IndexFamily.JOB, IndexLifecycleState.FAILED, "Simulated failure");
        assertThatThrownBy(() -> aliasResolver.resolveReadAlias(SearchEntityType.JOB))
                .isInstanceOf(SearchExecutionUnavailableException.class)
                .hasMessageContaining("not available for read queries");
    }

    @Test
    @DisplayName("3. Query builder constructs bounded JOB SearchRequest with multi-field text, keyword terms, filters, timeout, and _source includes")
    void testBuildJobSearchRequest() {
        NormalizedSearchQuery norm = queryNormalizer.normalize("Senior C++ .NET Café");
        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-job-01")
                .sanitizedQuery(norm.getCanonicalDisplayQuery())
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.JOB))
                .normalizedFilterMap(Map.of(
                        "workMode", "REMOTE",
                        "salaryMin", 120000,
                        "easyApply", true
                ))
                .page(1)
                .size(20)
                .sort("relevance")
                .build();

        SearchRequest request = queryBuilder.buildSearchRequest(SearchEntityType.JOB, criteria);

        assertThat(request.index()).containsExactly("hirrapp_jobs_read");
        assertThat(request.from()).isEqualTo(20);
        assertThat(request.size()).isEqualTo(20);
        assertThat(request.timeout()).isEqualTo("4500ms");
        assertThat(request.source().filter().includes()).contains("title", "attributes.skills", "attributes.workMode");

        assertThat(request.query().isBool()).isTrue();
        BoolQuery rootBool = request.query().bool();
        assertThat(rootBool.must()).hasSize(1);
        assertThat(rootBool.mustNot()).hasSize(1);
        // entityType=JOB, visibility=PUBLIC, status=active, workMode=remote, salaryMin, easyApply
        assertThat(rootBool.filter()).hasSize(6);

        // Verify lexical bool query contains multi_match (original + asciiFolded) + keyword/raw clauses
        Query lexicalQuery = rootBool.must().getFirst();
        assertThat(lexicalQuery.isBool()).isTrue();
        assertThat(lexicalQuery.bool().minimumShouldMatch()).isEqualTo("1");
        assertThat(lexicalQuery.bool().should()).hasSizeGreaterThanOrEqualTo(4);
    }

    @Test
    @DisplayName("4. Query builder rejects empty or unsearchable normalized query and never builds match_all")
    void testRejectsEmptyNormalizedQuery() {
        NormalizedSearchQuery emptyNorm = queryNormalizer.normalize("... !!! ???");
        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-empty")
                .sanitizedQuery("")
                .normalizedQuery(emptyNorm)
                .entityTypes(List.of(SearchEntityType.JOB))
                .page(0)
                .size(10)
                .build();

        assertThatThrownBy(() -> queryBuilder.buildSearchRequest(SearchEntityType.JOB, criteria))
                .isInstanceOf(SearchRequestValidationException.class);
    }

    @Test
    @DisplayName("5. Query builder enforces role and server-side tenant isolation on DOCUMENT and CANDIDATE queries")
    void testDocumentAndCandidateSecurityAndTenantIsolation() {
        NormalizedSearchQuery norm = queryNormalizer.normalize("Resume Java");

        // 1. Anonymous caller attempting CANDIDATE query -> AccessDeniedException
        ValidatedSearchCriteria anonCandidateCriteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-sec-1")
                .sanitizedQuery(norm.getCanonicalDisplayQuery())
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.CANDIDATE))
                .principal(null)
                .page(0)
                .size(10)
                .build();

        assertThatThrownBy(() -> queryBuilder.buildSearchRequest(SearchEntityType.CANDIDATE, anonCandidateCriteria))
                .isInstanceOf(AccessDeniedException.class);

        // 2. Recruiter WITHOUT tenant companyId attempting tenant-scoped DOCUMENT query -> AccessDeniedException
        SearchPrincipal recruiterWithoutTenant = SearchPrincipal.of(101L, "rec@notenant.com", "RECRUITER", null);
        ValidatedSearchCriteria missingTenantDocCriteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-sec-2")
                .sanitizedQuery(norm.getCanonicalDisplayQuery())
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.DOCUMENT))
                .effectiveTenantId(null)
                .principal(recruiterWithoutTenant)
                .page(0)
                .size(10)
                .build();

        assertThatThrownBy(() -> queryBuilder.buildSearchRequest(SearchEntityType.DOCUMENT, missingTenantDocCriteria))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("tenant context");

        // 3. Recruiter WITH trusted server-side companyId=42L -> builds DOCUMENT query with mandatory companyId=42 filter
        SearchPrincipal recruiterTenant42 = SearchPrincipal.of(102L, "rec@t42.com", "RECRUITER", 42L);
        ValidatedSearchCriteria validDocCriteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-sec-3")
                .sanitizedQuery(norm.getCanonicalDisplayQuery())
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.DOCUMENT))
                .effectiveTenantId(42L)
                .principal(recruiterTenant42)
                .page(0)
                .size(10)
                .build();

        SearchRequest docReq = queryBuilder.buildSearchRequest(SearchEntityType.DOCUMENT, validDocCriteria);
        assertThat(docReq.index()).containsExactly("hirrapp_documents_read");
        boolean hasCompanyFilter42 = docReq.query().bool().filter().stream()
                .anyMatch(q -> q.isTerm()
                        && "companyId".equals(q.term().field())
                        && "42".equals(q.term().value().stringValue()));
        assertThat(hasCompanyFilter42).isTrue();
    }
}

