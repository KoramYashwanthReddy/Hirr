package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.ranking.RankedDomainResult;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.SearchRelevanceRankingEngine;
import com.hyrrapp.search.ranking.company.CompanyRelevanceRankingStrategy;
import com.hyrrapp.search.ranking.document.DocumentRelevanceRankingStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test suite for Module 28 — Company and Document Relevance Ranking (Module 31).
 */
@DisplayName("Module 31 — Company and Document Ranking Regression Tests")
class CompanyAndDocumentRankingRegressionTest {

    private SearchRelevanceRankingEngine rankingEngine;
    private SearchRelevanceBenchmarkEngine benchmarkEngine;
    private EvaluationDataset dataset;

    @BeforeEach
    void setUp() {
        SearchRankingProperties properties = new SearchRankingProperties();
        CompanyRelevanceRankingStrategy companyStrategy = new CompanyRelevanceRankingStrategy();
        DocumentRelevanceRankingStrategy documentStrategy = new DocumentRelevanceRankingStrategy();

        rankingEngine = new SearchRelevanceRankingEngine(
                properties,
                List.of(companyStrategy, documentStrategy),
                null
        );

        benchmarkEngine = new SearchRelevanceBenchmarkEngine(rankingEngine, null, null, null);
        dataset = StandardRelevanceBenchmarkDatasets.canonicalDataset();
    }

    @Test
    @DisplayName("Should maintain high relevance ranking (NDCG@3 >= 0.85) for Company search queries")
    void shouldEvaluateCompanyQueryFintech() {
        BenchmarkQuery query = dataset.findQuery("COMP_01_FINTECH").orElseThrow();
        List<CompanySearchResultDto> fixtures = benchmarkEngine.createSyntheticCompanyFixtures();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("reg-comp-01")
                .sanitizedQuery(query.getQueryText())
                .sort("relevance")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("relevance")
                        .openSearchFieldPath("_score")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(10)
                .build();

        RankedDomainResult<CompanySearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.COMPANY, fixtures, criteria
        );

        List<String> actualRankedIds = result.getRankedItems().stream()
                .map(c -> "company:" + c.getId())
                .toList();

        // Apex Financial Technologies (company:301) must rank #1
        assertThat(actualRankedIds.get(0)).isEqualTo("company:301");

        double ndcg3 = RankingMetrics.ndcgAtK(actualRankedIds, query.getJudgments(), 3);
        double mrr = RankingMetrics.reciprocalRank(actualRankedIds, query.getJudgments(), RelevanceGrade.PARTIALLY_RELEVANT);

        assertThat(ndcg3).isGreaterThanOrEqualTo(0.85d);
        assertThat(mrr).isEqualTo(1.0d);
    }

    @Test
    @DisplayName("Should enforce strict commercial neutrality: subscription tier or customer value never boosts company rank")
    void shouldEnforceCommercialNeutrality() {
        CompanySearchResultDto freeTierCompany = CompanySearchResultDto.builder()
                .id(301L)
                .name("Fintech Innovations")
                .industry("Fintech")
                .status("ACTIVE")
                .score(2.0d)
                .build();

        CompanySearchResultDto enterpriseTierCompany = CompanySearchResultDto.builder()
                .id(302L)
                .name("Fintech Innovations")
                .industry("Fintech")
                .status("ACTIVE")
                .score(2.0d)
                .build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("neutrality-check")
                .sanitizedQuery("fintech innovations")
                .sort("relevance")
                .build();

        RankedDomainResult<CompanySearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.COMPANY, List.of(freeTierCompany, enterpriseTierCompany), criteria
        );

        // Identical match text must receive identical relevance scores regardless of tier
        assertThat(result.getRankedItems().get(0).getScore())
                .isEqualTo(result.getRankedItems().get(1).getScore());
    }

    @Test
    @DisplayName("Should maintain high relevance ranking (NDCG@3 >= 0.85) for recruitment document queries")
    void shouldEvaluateDocumentQueryPolicy() {
        BenchmarkQuery query = dataset.findQuery("DOC_01_OFFER_POLICY").orElseThrow();
        List<DocumentSearchResultDto> fixtures = benchmarkEngine.createSyntheticDocumentFixtures();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("reg-doc-01")
                .sanitizedQuery(query.getQueryText())
                .effectiveTenantId(1L) // Authorized tenant 1
                .sort("relevance")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("relevance")
                        .openSearchFieldPath("_score")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(10)
                .build();

        RankedDomainResult<DocumentSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.DOCUMENT, fixtures, criteria
        );

        List<String> actualRankedIds = result.getRankedItems().stream()
                .map(d -> "document:" + d.getId())
                .toList();

        // Recruitment Policy Guidelines (document:401) must rank #1
        assertThat(actualRankedIds.get(0)).isEqualTo("document:401");

        double ndcg3 = RankingMetrics.ndcgAtK(actualRankedIds, query.getJudgments(), 3);
        double mrr = RankingMetrics.reciprocalRank(actualRankedIds, query.getJudgments(), RelevanceGrade.PARTIALLY_RELEVANT);

        assertThat(ndcg3).isGreaterThanOrEqualTo(0.85d);
        assertThat(mrr).isEqualTo(1.0d);
    }

    @Test
    @DisplayName("Should enforce tenant isolation: cross-tenant documents must not receive valid scores")
    void shouldEnforceTenantIsolationGuard() {
        DocumentSearchResultDto tenant1Doc = DocumentSearchResultDto.builder()
                .id(401L)
                .title("Offer Letter Template")
                .companyId(1L)
                .isActive(true)
                .score(2.0d)
                .build();

        DocumentSearchResultDto tenant2Doc = DocumentSearchResultDto.builder()
                .id(402L)
                .title("Offer Letter Template")
                .companyId(2L) // Foreign tenant
                .isActive(true)
                .score(2.0d)
                .build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("tenant-guard-check")
                .sanitizedQuery("offer letter template")
                .effectiveTenantId(1L) // Authorized only for tenant 1
                .sort("relevance")
                .build();

        RankedDomainResult<DocumentSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.DOCUMENT, List.of(tenant2Doc, tenant1Doc), criteria
        );

        // Tenant 1 document must outrank foreign tenant 2 document; foreign doc score must be null
        assertThat(result.getRankedItems().get(0).getId()).isEqualTo(401L);
        assertThat(result.getRankedItems().get(1).getId()).isEqualTo(402L);
        assertThat(result.getRankedItems().get(1).getScore()).isNull();
    }
}
