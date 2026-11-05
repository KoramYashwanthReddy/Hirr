package com.hyrrapp.search.ranking.document;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentRelevanceRankingStrategyTest {

    private DocumentRelevanceRankingStrategy documentStrategy;
    private SearchRelevanceRankingEngine rankingEngine;

    @BeforeEach
    void setUp() {
        documentStrategy = new DocumentRelevanceRankingStrategy();
        SearchRankingProperties properties = new SearchRankingProperties();
        properties.setMaxBoundedScore(10_000.0d);
        rankingEngine = new SearchRelevanceRankingEngine(properties, List.of(documentStrategy));
    }

    @Test
    @DisplayName("Strategy registers for SearchEntityType.DOCUMENT with policy ID DOCUMENT_QUERY_RELEVANCE_V1")
    void testStrategyIdentity() {
        assertThat(documentStrategy.getSupportedEntityType()).isEqualTo(SearchEntityType.DOCUMENT);
        assertThat(documentStrategy.getPolicyId()).isEqualTo(DocumentRelevanceRankingStrategy.POLICY_ID);
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.DOCUMENT)).contains(documentStrategy);
    }

    @Test
    @DisplayName("Exact title phrase match awards maximum title boost of 2.50")
    void testExactTitlePhraseMatch() {
        ValidatedSearchCriteria criteria = buildCriteria("offer letter template", List.of("offer", "letter", "template"), List.of(), 10L);
        DocumentSearchResultDto doc = DocumentSearchResultDto.builder()
                .id(501L)
                .title("Standard Offer Letter Template")
                .documentCategory("OFFER_LETTER")
                .originalFilename("offer_template.docx")
                .companyId(10L)
                .isActive(true)
                .build();

        DocumentScoreBreakdown breakdown = documentStrategy.evaluateDocument(
                doc,
                ValidatedRelevanceScore.evaluate(10.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getTitleMatchBoost()).isEqualTo(2.50d);
        assertThat(breakdown.getCategoryMatchBoost()).isEqualTo(1.50d);
        assertThat(breakdown.getFilenameMatchBoost()).isEqualTo(1.00d);
        assertThat(breakdown.getCompositeScore()).isEqualTo(15.00d);
        assertThat(breakdown.getMatchQualityTier()).isEqualTo(DocumentMatchQualityTier.STRONG_QUERY_MATCH);
    }

    @Test
    @DisplayName("Category match awards 1.50 boost and classifies as STRONG_QUERY_MATCH")
    void testCategoryMatch() {
        ValidatedSearchCriteria criteria = buildCriteria("resume", List.of("resume"), List.of(), 10L);
        DocumentSearchResultDto doc = DocumentSearchResultDto.builder()
                .id(502L)
                .title("Candidate Profile Assessment")
                .documentCategory("RESUME")
                .originalFilename("cv_export_2026.pdf")
                .companyId(10L)
                .isActive(true)
                .build();

        DocumentScoreBreakdown breakdown = documentStrategy.evaluateDocument(
                doc,
                ValidatedRelevanceScore.evaluate(8.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getCategoryMatchBoost()).isEqualTo(1.50d);
        assertThat(breakdown.getCompositeScore()).isEqualTo(9.50d);
        assertThat(breakdown.getMatchQualityTier()).isEqualTo(DocumentMatchQualityTier.STRONG_QUERY_MATCH);
    }

    @Test
    @DisplayName("Filename match awards 1.00 boost")
    void testFilenameMatch() {
        ValidatedSearchCriteria criteria = buildCriteria("portfolio", List.of("portfolio"), List.of(), 10L);
        DocumentSearchResultDto doc = DocumentSearchResultDto.builder()
                .id(503L)
                .title("Design Submission")
                .documentCategory("ASSESSMENT")
                .originalFilename("senior_ux_portfolio.pdf")
                .companyId(10L)
                .isActive(true)
                .build();

        DocumentScoreBreakdown breakdown = documentStrategy.evaluateDocument(
                doc,
                ValidatedRelevanceScore.evaluate(5.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getFilenameMatchBoost()).isEqualTo(1.00d);
        assertThat(breakdown.getCompositeScore()).isEqualTo(6.00d);
        assertThat(breakdown.getMatchQualityTier()).isEqualTo(DocumentMatchQualityTier.PARTIAL_QUERY_MATCH);
    }

    @Test
    @DisplayName("Strict Tenant Isolation: cross-tenant document receives null composite score and MISSING_OR_UNUSABLE_SCORE")
    void testCrossTenantDocumentIsolation() {
        // Authorized tenant is 10L, but document belongs to tenant 20L
        ValidatedSearchCriteria criteria = buildCriteria("resume", List.of("resume"), List.of(), 10L);
        DocumentSearchResultDto foreignDoc = DocumentSearchResultDto.builder()
                .id(504L)
                .title("Confidential Resume")
                .documentCategory("RESUME")
                .companyId(20L)
                .isActive(true)
                .build();

        DocumentScoreBreakdown breakdown = documentStrategy.evaluateDocument(
                foreignDoc,
                ValidatedRelevanceScore.evaluate(15.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getCompositeScore()).isNull();
        assertThat(breakdown.getMatchQualityTier()).isEqualTo(DocumentMatchQualityTier.MISSING_OR_UNUSABLE_SCORE);
    }

    @Test
    @DisplayName("Inactive document receives null composite score and MISSING_OR_UNUSABLE_SCORE tier")
    void testInactiveDocumentLifecycleGuard() {
        ValidatedSearchCriteria criteria = buildCriteria("resume", List.of("resume"), List.of(), 10L);
        DocumentSearchResultDto inactiveDoc = DocumentSearchResultDto.builder()
                .id(505L)
                .title("Archived Resume")
                .documentCategory("RESUME")
                .companyId(10L)
                .isActive(false)
                .build();

        DocumentScoreBreakdown breakdown = documentStrategy.evaluateDocument(
                inactiveDoc,
                ValidatedRelevanceScore.evaluate(12.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getCompositeScore()).isNull();
        assertThat(breakdown.getMatchQualityTier()).isEqualTo(DocumentMatchQualityTier.MISSING_OR_UNUSABLE_SCORE);
    }

    @Test
    @DisplayName("Missing or invalid retrieval score is never fabricated")
    void testMissingOrInvalidRetrievalScore() {
        ValidatedSearchCriteria criteria = buildCriteria("policy", List.of("policy"), List.of(), 10L);
        DocumentSearchResultDto doc = DocumentSearchResultDto.builder()
                .id(506L)
                .title("Company Security Policy")
                .companyId(10L)
                .isActive(true)
                .build();

        DocumentScoreBreakdown breakdownMissing = documentStrategy.evaluateDocument(
                doc,
                ValidatedRelevanceScore.evaluate(null, 10_000.0d),
                criteria
        );
        assertThat(breakdownMissing.getCompositeScore()).isNull();
        assertThat(breakdownMissing.getMatchQualityTier()).isEqualTo(DocumentMatchQualityTier.MISSING_OR_UNUSABLE_SCORE);

        DocumentScoreBreakdown breakdownNegative = documentStrategy.evaluateDocument(
                doc,
                ValidatedRelevanceScore.evaluate(-1.0d, 10_000.0d),
                criteria
        );
        assertThat(breakdownNegative.getCompositeScore()).isNull();
        assertThat(breakdownNegative.getMatchQualityTier()).isEqualTo(DocumentMatchQualityTier.MISSING_OR_UNUSABLE_SCORE);

        DocumentScoreBreakdown breakdownNaN = documentStrategy.evaluateDocument(
                doc,
                ValidatedRelevanceScore.evaluate(Double.NaN, 10_000.0d),
                criteria
        );
        assertThat(breakdownNaN.getCompositeScore()).isNull();
        assertThat(breakdownNaN.getMatchQualityTier()).isEqualTo(DocumentMatchQualityTier.MISSING_OR_UNUSABLE_SCORE);
    }

    @Test
    @DisplayName("Candidate privacy and neutrality: candidate ID, file size, mime type, and verification status never bias relevance")
    void testCandidatePrivacyAndNeutrality() {
        ValidatedSearchCriteria criteria = buildCriteria("handbook", List.of("handbook"), List.of(), 10L);

        DocumentSearchResultDto docA = DocumentSearchResultDto.builder()
                .id(601L)
                .title("Employee Handbook")
                .documentCategory("POLICY")
                .companyId(10L)
                .candidateId(null)
                .fileSize(1024L)
                .mimeType("application/pdf")
                .verificationStatus("UNVERIFIED")
                .isActive(true)
                .score(10.0d)
                .build();

        DocumentSearchResultDto docB = DocumentSearchResultDto.builder()
                .id(602L)
                .title("Employee Handbook")
                .documentCategory("POLICY")
                .companyId(10L)
                .candidateId(99999L)
                .fileSize(10485760L)
                .mimeType("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                .verificationStatus("VERIFIED")
                .isActive(true)
                .score(10.0d)
                .build();

        DocumentScoreBreakdown breakdownA = documentStrategy.evaluateDocument(
                docA,
                ValidatedRelevanceScore.evaluate(10.0d, 10_000.0d),
                criteria
        );
        DocumentScoreBreakdown breakdownB = documentStrategy.evaluateDocument(
                docB,
                ValidatedRelevanceScore.evaluate(10.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdownA.getCompositeScore())
                .isEqualTo(breakdownB.getCompositeScore())
                .isEqualTo(12.50d);
    }

    @Test
    @DisplayName("Explicit sort file_size_desc is preserved and bypasses relevance re-ranking")
    void testExplicitSortPreserved() {
        DocumentSearchResultDto d1 = DocumentSearchResultDto.builder().id(1L).fileSize(100L).score(50.0).companyId(10L).isActive(true).build();
        DocumentSearchResultDto d2 = DocumentSearchResultDto.builder().id(2L).fileSize(10000L).score(10.0).companyId(10L).isActive(true).build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-m28-sort")
                .sort("file_size_desc")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("file_size_desc")
                        .openSearchFieldPath("attributes.fileSize")
                        .direction("DESC")
                        .build())
                .effectiveTenantId(10L)
                .build();

        RankedDomainResult<DocumentSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.DOCUMENT,
                List.of(d2, d1),
                criteria
        );

        assertThat(result.getDiagnostics().isExplicitSortPreserved()).isTrue();
        assertThat(result.getRankedItems()).containsExactly(d2, d1);
    }

    @Test
    @DisplayName("Empty or null candidates list is handled safely")
    void testEmptyCandidates() {
        ValidatedSearchCriteria criteria = buildCriteria("policy", List.of("policy"), List.of(), 10L);
        List<RankingCandidate<DocumentSearchResultDto>> scored = documentStrategy.scoreCandidates(List.of(), criteria);
        assertThat(scored).isEmpty();

        List<RankingCandidate<DocumentSearchResultDto>> scoredNull = documentStrategy.scoreCandidates(null, criteria);
        assertThat(scoredNull).isEmpty();
    }

    private ValidatedSearchCriteria buildCriteria(
            String matchingQuery,
            List<String> tokens,
            List<String> synonyms,
            Long tenantId) {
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
                .correlationId("corr-m28-doc-unit")
                .sanitizedQuery(matchingQuery)
                .normalizedQuery(norm)
                .interpretedQuery(interp)
                .effectiveTenantId(tenantId)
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

