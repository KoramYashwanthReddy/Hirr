package com.hyrrapp.search.cache;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class SearchCacheKeyBuilderTest {

    @Mock
    private SearchAuthorizationService authorizationService;

    private SearchCacheProperties properties;
    private SearchCacheKeyBuilder keyBuilder;

    @BeforeEach
    void setUp() {
        properties = new SearchCacheProperties();
        properties.setKeyPrefix("hyrrapp:search:");
        keyBuilder = new SearchCacheKeyBuilder(properties, authorizationService);
    }

    @Test
    @DisplayName("Should generate deterministic keys for identical requests")
    void testDeterministicKeyGeneration() {
        SearchPrincipal user = SearchPrincipal.of(1L, "user@test.com", "USER", null);

        ValidatedSearchCriteria criteria1 = ValidatedSearchCriteria.builder()
                .sanitizedQuery("software engineer")
                .normalizedQuery(NormalizedSearchQuery.builder()
                        .canonicalDisplayQuery("software engineer")
                        .normalizedMatchingQuery("software engineer")
                        .build())
                .entityTypes(List.of(SearchEntityType.JOB))
                .effectiveTenantId(null)
                .principal(user)
                .sort("relevance")
                .page(0)
                .size(20)
                .normalizedFilterMap(Map.of("department", "Engineering"))
                .build();

        ValidatedSearchCriteria criteria2 = ValidatedSearchCriteria.builder()
                .sanitizedQuery("software engineer")
                .normalizedQuery(NormalizedSearchQuery.builder()
                        .canonicalDisplayQuery("software engineer")
                        .normalizedMatchingQuery("software engineer")
                        .build())
                .entityTypes(List.of(SearchEntityType.JOB))
                .effectiveTenantId(null)
                .principal(user)
                .sort("relevance")
                .page(0)
                .size(20)
                .normalizedFilterMap(Map.of("department", "Engineering"))
                .build();

        String key1 = keyBuilder.buildUnifiedSearchKey(criteria1);
        String key2 = keyBuilder.buildUnifiedSearchKey(criteria2);

        assertThat(key1).isNotNull().isEqualTo(key2);
        assertThat(key1).startsWith("hyrrapp:search:unified:global:USER:job:software engineer:");
    }

    @Test
    @DisplayName("Should produce different keys when query, tenant, or filter changes")
    void testCollisionResistance() {
        SearchPrincipal recruiter = SearchPrincipal.of(2L, "recruiter@corp.com", "RECRUITER", 10L);
        lenient().when(authorizationService.isRecruiterOrAdmin(recruiter)).thenReturn(true);

        ValidatedSearchCriteria base = ValidatedSearchCriteria.builder()
                .sanitizedQuery("java developer")
                .normalizedQuery(NormalizedSearchQuery.builder()
                        .canonicalDisplayQuery("java developer")
                        .normalizedMatchingQuery("java developer")
                        .build())
                .entityTypes(List.of(SearchEntityType.JOB))
                .effectiveTenantId(10L)
                .principal(recruiter)
                .sort("date")
                .page(0)
                .size(20)
                .normalizedFilterMap(Map.of("location", "Remote"))
                .build();

        ValidatedSearchCriteria differentQuery = base.toBuilder()
                .sanitizedQuery("kotlin developer")
                .normalizedQuery(NormalizedSearchQuery.builder()
                        .canonicalDisplayQuery("kotlin developer")
                        .normalizedMatchingQuery("kotlin developer")
                        .build())
                .build();

        ValidatedSearchCriteria differentTenant = base.toBuilder()
                .effectiveTenantId(20L)
                .build();

        ValidatedSearchCriteria differentFilter = base.toBuilder()
                .normalizedFilterMap(Map.of("location", "Onsite"))
                .build();

        String baseKey = keyBuilder.buildUnifiedSearchKey(base);
        String diffQueryKey = keyBuilder.buildUnifiedSearchKey(differentQuery);
        String diffTenantKey = keyBuilder.buildUnifiedSearchKey(differentTenant);
        String diffFilterKey = keyBuilder.buildUnifiedSearchKey(differentFilter);

        assertThat(baseKey).isNotEqualTo(diffQueryKey);
        assertThat(baseKey).isNotEqualTo(diffTenantKey);
        assertThat(baseKey).isNotEqualTo(diffFilterKey);
        assertThat(baseKey).contains(":t10:RECRUITER:job:java developer:");
        assertThat(diffTenantKey).contains(":t20:RECRUITER:job:java developer:");
    }

    @Test
    @DisplayName("Should generate correctly partitioned facet keys")
    void testFacetKeys() {
        SearchPrincipal admin = SearchPrincipal.of(99L, "admin@hyrr.com", "ADMIN", null);
        lenient().when(authorizationService.isPlatformAdmin(admin)).thenReturn(true);

        String globalFacetKey = keyBuilder.buildFacetKey(null, admin);
        String tenantFacetKey = keyBuilder.buildFacetKey(15L, admin);

        assertThat(globalFacetKey).isEqualTo("hyrrapp:search:facets:global:ADMIN");
        assertThat(tenantFacetKey).isEqualTo("hyrrapp:search:facets:t15:ADMIN");
    }

    @Test
    @DisplayName("Should generate correctly partitioned typeahead and suggestion keys")
    void testTypeaheadAndSuggestionKeys() {
        String typeaheadKey = keyBuilder.buildTypeaheadKey("soft", "job", null, null);
        String suggestionKey = keyBuilder.buildSuggestionKey("engi", 5L, null);

        assertThat(typeaheadKey).isEqualTo("hyrrapp:search:typeahead:global:PUBLIC:job:soft");
        assertThat(suggestionKey).isEqualTo("hyrrapp:search:suggest:t5:PUBLIC:all:engi");
    }
}
