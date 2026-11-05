package com.hyrrapp.search.ranking.company;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.interpretation.InterpretedSearchQuery;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.ranking.RankedDomainResult;
import com.hyrrapp.search.ranking.RankingCandidate;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.SearchRelevanceRankingEngine;
import com.hyrrapp.search.ranking.ValidatedRelevanceScore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyRelevanceRankingStrategyTest {

    private CompanyRelevanceRankingStrategy companyStrategy;
    private SearchRelevanceRankingEngine rankingEngine;

    @BeforeEach
    void setUp() {
        companyStrategy = new CompanyRelevanceRankingStrategy();
        SearchRankingProperties properties = new SearchRankingProperties();
        properties.setMaxBoundedScore(10_000.0d);
        rankingEngine = new SearchRelevanceRankingEngine(properties, List.of(companyStrategy));
    }

    @Test
    @DisplayName("Strategy registers for SearchEntityType.COMPANY with policy ID COMPANY_QUERY_RELEVANCE_V1")
    void testStrategyIdentity() {
        assertThat(companyStrategy.getSupportedEntityType()).isEqualTo(SearchEntityType.COMPANY);
        assertThat(companyStrategy.getPolicyId()).isEqualTo(CompanyRelevanceRankingStrategy.POLICY_ID);
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.COMPANY)).contains(companyStrategy);
    }

    @Test
    @DisplayName("Exact name phrase match awards maximum name boost of 2.50")
    void testExactNamePhraseMatch() {
        ValidatedSearchCriteria criteria = buildCriteria("acme cloud", List.of("acme", "cloud"), List.of());
        CompanySearchResultDto company = CompanySearchResultDto.builder()
                .id(101L)
                .name("Acme Cloud Solutions")
                .industry("Software")
                .location("New York")
                .description("Cloud computing platform")
                .status("ACTIVE")
                .build();

        CompanyScoreBreakdown breakdown = companyStrategy.evaluateCompany(
                company,
                ValidatedRelevanceScore.evaluate(10.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getNameMatchBoost()).isEqualTo(2.50d);
        assertThat(breakdown.getDescriptionMatchBoost()).isEqualTo(0.50d);
        assertThat(breakdown.getCompositeScore()).isEqualTo(13.00d);
        assertThat(breakdown.getMatchQualityTier()).isEqualTo(CompanyMatchQualityTier.STRONG_QUERY_MATCH);
    }

    @Test
    @DisplayName("Industry match awards 1.50 primary boost and classifies as STRONG_QUERY_MATCH")
    void testIndustryMatch() {
        ValidatedSearchCriteria criteria = buildCriteria("fintech", List.of("fintech"), List.of());
        CompanySearchResultDto company = CompanySearchResultDto.builder()
                .id(102L)
                .name("Global Horizon Ltd")
                .industry("Fintech & Payments")
                .location("London")
                .status("ACTIVE")
                .build();

        CompanyScoreBreakdown breakdown = companyStrategy.evaluateCompany(
                company,
                ValidatedRelevanceScore.evaluate(8.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getIndustryMatchBoost()).isEqualTo(1.50d);
        assertThat(breakdown.getCompositeScore()).isEqualTo(9.50d);
        assertThat(breakdown.getMatchQualityTier()).isEqualTo(CompanyMatchQualityTier.STRONG_QUERY_MATCH);
    }

    @Test
    @DisplayName("Synonym in industry awards 0.75 boost")
    void testIndustrySynonymMatch() {
        ValidatedSearchCriteria criteria = buildCriteria("banking", List.of("banking"), List.of("fintech"));
        CompanySearchResultDto company = CompanySearchResultDto.builder()
                .id(103L)
                .name("Alpha Systems")
                .industry("Fintech")
                .status("ACTIVE")
                .build();

        CompanyScoreBreakdown breakdown = companyStrategy.evaluateCompany(
                company,
                ValidatedRelevanceScore.evaluate(5.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getIndustryMatchBoost()).isEqualTo(0.75d);
        assertThat(breakdown.getCompositeScore()).isEqualTo(5.75d);
        assertThat(breakdown.getMatchQualityTier()).isEqualTo(CompanyMatchQualityTier.PARTIAL_QUERY_MATCH);
    }

    @Test
    @DisplayName("Location and description alignment award 0.50 boost each")
    void testLocationAndDescriptionAlignment() {
        ValidatedSearchCriteria criteria = buildCriteria("berlin robotics", List.of("berlin", "robotics"), List.of());
        CompanySearchResultDto company = CompanySearchResultDto.builder()
                .id(104L)
                .name("Innovate Corp")
                .industry("Manufacturing")
                .location("Berlin, Germany")
                .description("Advanced robotics engineering")
                .status("ACTIVE")
                .build();

        CompanyScoreBreakdown breakdown = companyStrategy.evaluateCompany(
                company,
                ValidatedRelevanceScore.evaluate(6.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getLocationMatchBoost()).isEqualTo(0.50d);
        assertThat(breakdown.getDescriptionMatchBoost()).isEqualTo(0.50d);
        assertThat(breakdown.getCompositeScore()).isEqualTo(7.00d);
    }

    @Test
    @DisplayName("Non-ACTIVE company receives null composite score and MISSING_OR_UNUSABLE_SCORE tier")
    void testNonActiveCompanyLifecycleGuard() {
        ValidatedSearchCriteria criteria = buildCriteria("acme", List.of("acme"), List.of());
        CompanySearchResultDto inactiveCompany = CompanySearchResultDto.builder()
                .id(105L)
                .name("Acme Corp")
                .industry("Software")
                .status("INACTIVE")
                .build();

        CompanyScoreBreakdown breakdown = companyStrategy.evaluateCompany(
                inactiveCompany,
                ValidatedRelevanceScore.evaluate(15.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getCompositeScore()).isNull();
        assertThat(breakdown.getMatchQualityTier()).isEqualTo(CompanyMatchQualityTier.MISSING_OR_UNUSABLE_SCORE);
    }

    @Test
    @DisplayName("Missing or invalid retrieval score is never fabricated")
    void testMissingOrInvalidRetrievalScore() {
        ValidatedSearchCriteria criteria = buildCriteria("acme", List.of("acme"), List.of());
        CompanySearchResultDto company = CompanySearchResultDto.builder()
                .id(106L)
                .name("Acme Corp")
                .status("ACTIVE")
                .build();

        CompanyScoreBreakdown breakdownMissing = companyStrategy.evaluateCompany(
                company,
                ValidatedRelevanceScore.evaluate(null, 10_000.0d),
                criteria
        );
        assertThat(breakdownMissing.getCompositeScore()).isNull();
        assertThat(breakdownMissing.getMatchQualityTier()).isEqualTo(CompanyMatchQualityTier.MISSING_OR_UNUSABLE_SCORE);

        CompanyScoreBreakdown breakdownNegative = companyStrategy.evaluateCompany(
                company,
                ValidatedRelevanceScore.evaluate(-2.5d, 10_000.0d),
                criteria
        );
        assertThat(breakdownNegative.getCompositeScore()).isNull();
        assertThat(breakdownNegative.getMatchQualityTier()).isEqualTo(CompanyMatchQualityTier.MISSING_OR_UNUSABLE_SCORE);

        CompanyScoreBreakdown breakdownNaN = companyStrategy.evaluateCompany(
                company,
                ValidatedRelevanceScore.evaluate(Double.NaN, 10_000.0d),
                criteria
        );
        assertThat(breakdownNaN.getCompositeScore()).isNull();
        assertThat(breakdownNaN.getMatchQualityTier()).isEqualTo(CompanyMatchQualityTier.MISSING_OR_UNUSABLE_SCORE);
    }

    @Test
    @DisplayName("Commercial neutrality: verified badge, active jobs count, and size range never bias relevance score")
    void testCommercialNeutrality() {
        ValidatedSearchCriteria criteria = buildCriteria("cloud", List.of("cloud"), List.of());

        CompanySearchResultDto basicCompany = CompanySearchResultDto.builder()
                .id(201L)
                .name("Cloud Base")
                .industry("Tech")
                .verified(false)
                .activeJobsCount(0)
                .sizeRange("1-10")
                .website(null)
                .status("ACTIVE")
                .score(10.0d)
                .build();

        CompanySearchResultDto premiumCompany = CompanySearchResultDto.builder()
                .id(202L)
                .name("Cloud Base")
                .industry("Tech")
                .verified(true)
                .activeJobsCount(500)
                .sizeRange("10000+")
                .website("https://cloudbase.example.com")
                .status("ACTIVE")
                .score(10.0d)
                .build();

        CompanyScoreBreakdown breakdownBasic = companyStrategy.evaluateCompany(
                basicCompany,
                ValidatedRelevanceScore.evaluate(10.0d, 10_000.0d),
                criteria
        );
        CompanyScoreBreakdown breakdownPremium = companyStrategy.evaluateCompany(
                premiumCompany,
                ValidatedRelevanceScore.evaluate(10.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdownBasic.getCompositeScore())
                .isEqualTo(breakdownPremium.getCompositeScore())
                .isEqualTo(12.50d);
    }

    @Test
    @DisplayName("Explicit sort active_jobs_desc is preserved and bypasses relevance re-ranking")
    void testExplicitSortPreserved() {
        CompanySearchResultDto c1 = CompanySearchResultDto.builder().id(1L).name("Small Corp").activeJobsCount(1).score(50.0).status("ACTIVE").build();
        CompanySearchResultDto c2 = CompanySearchResultDto.builder().id(2L).name("Huge Corp").activeJobsCount(100).score(10.0).status("ACTIVE").build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-m28-sort")
                .sort("active_jobs_desc")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("active_jobs_desc")
                        .openSearchFieldPath("attributes.activeJobsCount")
                        .direction("DESC")
                        .build())
                .build();

        RankedDomainResult<CompanySearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.COMPANY,
                List.of(c2, c1),
                criteria
        );

        assertThat(result.getDiagnostics().isExplicitSortPreserved()).isTrue();
        assertThat(result.getRankedItems()).containsExactly(c2, c1);
    }

    @Test
    @DisplayName("Empty or null candidates list is handled safely")
    void testEmptyCandidates() {
        ValidatedSearchCriteria criteria = buildCriteria("cloud", List.of("cloud"), List.of());
        List<RankingCandidate<CompanySearchResultDto>> scored = companyStrategy.scoreCandidates(List.of(), criteria);
        assertThat(scored).isEmpty();

        List<RankingCandidate<CompanySearchResultDto>> scoredNull = companyStrategy.scoreCandidates(null, criteria);
        assertThat(scoredNull).isEmpty();
    }

    private ValidatedSearchCriteria buildCriteria(
            String matchingQuery,
            List<String> tokens,
            List<String> synonyms) {
        NormalizedSearchQuery norm = NormalizedSearchQuery.builder()
                .canonicalDisplayQuery(matchingQuery)
                .normalizedMatchingQuery(matchingQuery)
                .asciiFoldedQuery(matchingQuery)
                .tokens(tokens)
                .tokenCount(tokens.size())
                .build();
        InterpretedSearchQuery interp = InterpretedSearchQuery.builder()
                .originalNormalizedQuery(norm)
                .synonymAlternatives(synonyms)
                .typoRecoveryCandidates(List.of())
                .build();
        return ValidatedSearchCriteria.builder()
                .correlationId("corr-m28-unit")
                .sanitizedQuery(matchingQuery)
                .normalizedQuery(norm)
                .interpretedQuery(interp)
                .sort("relevance")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("relevance")
                        .openSearchFieldPath("_score")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(20)
                .build();
    }
}

