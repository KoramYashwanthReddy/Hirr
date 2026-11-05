package com.hyrrapp.search.ranking.candidate;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.interpretation.InterpretedSearchQuery;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.ranking.RankedDomainResult;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.SearchRelevanceRankingEngine;
import com.hyrrapp.search.ranking.ValidatedRelevanceScore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprehensive unit test suite for Module 26 — People and Candidate Relevance Ranking.
 *
 * <p>Covers:
 * <ul>
 *   <li>16.1 Strategy registration and domain isolation tests</li>
 *   <li>16.2 Query-to-candidate relevance scoring formula and match-quality tier tests</li>
 *   <li>16.3 Candidate missing/incomplete data, bounded text, and invalid score tests</li>
 *   <li>16.4 Explicit sorting and deterministic tie-breaking tests</li>
 *   <li>16.5 Privacy and prohibited ranking signal invariance tests</li>
 * </ul>
 */
class CandidateRelevanceRankingStrategyTest {

    private CandidateRelevanceRankingStrategy candidateStrategy;
    private SearchRelevanceRankingEngine rankingEngine;

    @BeforeEach
    void setUp() {
        candidateStrategy = new CandidateRelevanceRankingStrategy();
        rankingEngine = new SearchRelevanceRankingEngine(
                new SearchRankingProperties(),
                List.of(candidateStrategy)
        );
    }

    // =========================================================================
    // 16.1 Strategy Registration & Domain Isolation Tests
    // =========================================================================

    @Test
    @DisplayName("16.1: Registers CandidateRelevanceRankingStrategy exclusively for CANDIDATE and leaves JOB, COMPANY, and DOCUMENT on baseline policy")
    void registersCandidateStrategyExclusivelyForCandidateDomain() {
        assertThat(candidateStrategy.getSupportedEntityType()).isEqualTo(SearchEntityType.CANDIDATE);
        assertThat(candidateStrategy.getPolicyId()).isEqualTo("CANDIDATE_QUERY_RELEVANCE_V1");
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.CANDIDATE)).contains(candidateStrategy);
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.JOB)).isEmpty();
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.COMPANY)).isEmpty();
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.DOCUMENT)).isEmpty();

        ValidatedSearchCriteria criteria = buildCriteria("java kubernetes", List.of("java", "kubernetes"), List.of());

        RankedDomainResult<CandidateSearchResultDto> candResult = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE,
                List.of(CandidateSearchResultDto.builder().id(10L).fullName("Cand").skills(List.of("Java")).score(5.0).build()),
                criteria
        );
        assertThat(candResult.getPolicyId()).isEqualTo(CandidateRelevanceRankingStrategy.POLICY_ID);

        RankedDomainResult<JobSearchResultDto> jobResult = rankingEngine.rankDomainItems(
                SearchEntityType.JOB,
                List.of(JobSearchResultDto.builder().id(20L).title("Java Dev").skills(List.of("Java")).score(5.0).build()),
                criteria
        );
        assertThat(jobResult.getPolicyId()).isEqualTo(SearchRankingProperties.DEFAULT_BASELINE_POLICY_ID);

        RankedDomainResult<CompanySearchResultDto> companyResult = rankingEngine.rankDomainItems(
                SearchEntityType.COMPANY,
                List.of(CompanySearchResultDto.builder().id(30L).name("Java Corp").score(5.0).build()),
                criteria
        );
        assertThat(companyResult.getPolicyId()).isEqualTo(SearchRankingProperties.DEFAULT_BASELINE_POLICY_ID);

        RankedDomainResult<DocumentSearchResultDto> docResult = rankingEngine.rankDomainItems(
                SearchEntityType.DOCUMENT,
                List.of(DocumentSearchResultDto.builder().id(40L).title("Resume").score(5.0).build()),
                criteria
        );
        assertThat(docResult.getPolicyId()).isEqualTo(SearchRankingProperties.DEFAULT_BASELINE_POLICY_ID);
    }

    // =========================================================================
    // 16.2 Relevance Scoring Formula & Match Tier Tests
    // =========================================================================

    @Test
    @DisplayName("16.2: Computes documented composite score from base score, exact skills (+1.50/skill up to +4.50), synonym skills (+0.75), headline (+2.00 phrase / +0.75 token), and location (+0.50)")
    void computesDocumentedCompositeScoreAndClassifiesMatchTiers() {
        ValidatedSearchCriteria criteria = buildCriteria(
                "java architect",
                List.of("java", "architect"),
                List.of("spring")
        );

        // Candidate 1: Strong match (exact headline phrase +2.00, primary skill "java" +1.50, synonym skill "spring" +0.75) -> base 6.0 + 4.25 = 10.25
        CandidateSearchResultDto strongCand = CandidateSearchResultDto.builder()
                .id(101L)
                .fullName("Candidate One")
                .headline("Senior Java Architect")
                .skills(List.of("Java", "Spring", "PostgreSQL"))
                .location("Remote")
                .score(6.0d)
                .build();

        CandidateScoreBreakdown strongBreakdown = candidateStrategy.evaluateCandidate(
                strongCand,
                ValidatedRelevanceScore.evaluate(6.0d, 10_000.0d),
                criteria
        );
        assertThat(strongBreakdown.getBaseRetrievalScore()).isEqualTo(6.0d);
        assertThat(strongBreakdown.getSkillMatchBoost()).isEqualTo(2.25d); // 1.50 (java) + 0.75 (spring)
        assertThat(strongBreakdown.getHeadlineMatchBoost()).isEqualTo(2.00d); // full phrase "java architect"
        assertThat(strongBreakdown.getLocationMatchBoost()).isEqualTo(0.0d);
        assertThat(strongBreakdown.getCompositeScore()).isEqualTo(10.25d);
        assertThat(strongBreakdown.getMatchQualityTier()).isEqualTo(CandidateMatchQualityTier.STRONG_MATCH);

        // Candidate 2: Partial match (1 headline token "architect" +0.75, no matching skills) -> base 7.0 + 0.75 = 7.75
        CandidateSearchResultDto partialCand = CandidateSearchResultDto.builder()
                .id(102L)
                .fullName("Candidate Two")
                .headline("Cloud Solutions Architect")
                .skills(List.of("AWS", "Terraform"))
                .location("Remote")
                .score(7.0d)
                .build();

        CandidateScoreBreakdown partialBreakdown = candidateStrategy.evaluateCandidate(
                partialCand,
                ValidatedRelevanceScore.evaluate(7.0d, 10_000.0d),
                criteria
        );
        assertThat(partialBreakdown.getSkillMatchBoost()).isEqualTo(0.0d);
        assertThat(partialBreakdown.getHeadlineMatchBoost()).isEqualTo(0.75d);
        assertThat(partialBreakdown.getCompositeScore()).isEqualTo(7.75d);
        assertThat(partialBreakdown.getMatchQualityTier()).isEqualTo(CandidateMatchQualityTier.PARTIAL_MATCH);

        // Candidate 3: Weak/broad match (base 6.5, no skill/headline/location alignment) -> composite 6.5
        CandidateSearchResultDto weakCand = CandidateSearchResultDto.builder()
                .id(103L)
                .fullName("Candidate Three")
                .headline("Backend Developer")
                .skills(List.of("Python"))
                .location("Remote")
                .score(6.5d)
                .build();

        CandidateScoreBreakdown weakBreakdown = candidateStrategy.evaluateCandidate(
                weakCand,
                ValidatedRelevanceScore.evaluate(6.5d, 10_000.0d),
                criteria
        );
        assertThat(weakBreakdown.getCompositeScore()).isEqualTo(6.5d);
        assertThat(weakBreakdown.getMatchQualityTier()).isEqualTo(CandidateMatchQualityTier.WEAK_OR_BROAD_MATCH);

        // Verify ranking order promotes strongCand (10.25) above partialCand (7.75) above weakCand (6.50)
        RankedDomainResult<CandidateSearchResultDto> ranked = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE,
                List.of(partialCand, weakCand, strongCand),
                criteria
        );
        assertThat(ranked.getRankedItems())
                .extracting(CandidateSearchResultDto::getId)
                .containsExactly(101L, 102L, 103L);
    }

    @Test
    @DisplayName("16.2: Caps skill match boost at +4.50 even when more than 3 query tokens match candidate skills")
    void capsSkillMatchBoostAtConfiguredMaximum() {
        ValidatedSearchCriteria criteria = buildCriteria(
                "java spring kubernetes docker kafka",
                List.of("java", "spring", "kubernetes", "docker", "kafka"),
                List.of()
        );

        CandidateSearchResultDto multiSkillCandidate = CandidateSearchResultDto.builder()
                .id(1L)
                .fullName("Polyglot Engineer")
                .skills(List.of("Java", "Spring", "Kubernetes", "Docker", "Kafka"))
                .score(5.0d)
                .build();

        CandidateScoreBreakdown breakdown = candidateStrategy.evaluateCandidate(
                multiSkillCandidate,
                ValidatedRelevanceScore.evaluate(5.0d, 10_000.0d),
                criteria
        );

        assertThat(breakdown.getMatchedSkillCount()).isEqualTo(5);
        assertThat(breakdown.getSkillMatchBoost()).isEqualTo(CandidateRelevanceRankingStrategy.MAX_SKILL_MATCH_BOOST);
        assertThat(breakdown.getCompositeScore()).isEqualTo(9.50d);
    }

    // =========================================================================
    // 16.3 Candidate Missing Data, Long Text & Invalid Score Tests
    // =========================================================================

    @Test
    @DisplayName("16.3: Handles missing skills, null headline, null location, and missing/invalid scores safely without fabricating scores or penalizing missing optional fields")
    void handlesMissingFieldsAndInvalidScoresSafelyWithoutFabrication() {
        ValidatedSearchCriteria criteria = buildCriteria("java", List.of("java"), List.of());

        CandidateSearchResultDto sparseValidScore = CandidateSearchResultDto.builder()
                .id(10L)
                .fullName("Sparse Profile")
                .headline(null)
                .location(null)
                .skills(null)
                .experienceYears(null)
                .score(8.0d)
                .build();

        CandidateSearchResultDto missingScoreCandidate = CandidateSearchResultDto.builder()
                .id(20L)
                .fullName("Missing Score")
                .headline("Java Architect")
                .skills(List.of("Java"))
                .score(null)
                .build();

        CandidateSearchResultDto nanScoreCandidate = CandidateSearchResultDto.builder()
                .id(30L)
                .fullName("NaN Score")
                .headline("Java Lead")
                .skills(List.of("Java"))
                .score(Double.NaN)
                .build();

        RankedDomainResult<CandidateSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE,
                List.of(missingScoreCandidate, nanScoreCandidate, sparseValidScore),
                criteria
        );

        assertThat(result.getRankedItems())
                .extracting(CandidateSearchResultDto::getId)
                .containsExactly(10L, 20L, 30L);

        // Sparse candidate with valid retrieval score keeps exact 8.0 score; missing/NaN candidates stay null (never fabricated!)
        assertThat(result.getRankedItems().get(0).getScore()).isEqualTo(8.0d);
        assertThat(result.getRankedItems().get(1).getScore()).isNull();
        assertThat(result.getRankedItems().get(2).getScore()).isNull();
    }

    @Test
    @DisplayName("16.3: Safely bounds long headline strings and large skill lists without error and keeps distinct candidates with identical names separate")
    void boundsLongTextAndKeepsDistinctCandidatesWithSameNameSeparate() {
        ValidatedSearchCriteria criteria = buildCriteria("java", List.of("java"), List.of());

        String veryLongHeadline = "Java ".repeat(200);
        List<String> fortySkills = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            fortySkills.add("Skill_" + i);
        }
        fortySkills.set(0, "Java");

        CandidateSearchResultDto candA = CandidateSearchResultDto.builder()
                .id(501L)
                .fullName("Alex Sharma")
                .headline(veryLongHeadline)
                .skills(fortySkills)
                .score(6.0d)
                .build();

        CandidateSearchResultDto candB = CandidateSearchResultDto.builder()
                .id(502L)
                .fullName("Alex Sharma")
                .headline("Backend Engineer")
                .skills(List.of("Java"))
                .score(6.0d)
                .build();

        RankedDomainResult<CandidateSearchResultDto> ranked = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE,
                List.of(candB, candA),
                criteria
        );

        assertThat(ranked.getRankedItems()).hasSize(2);
        assertThat(ranked.getRankedItems()).extracting(CandidateSearchResultDto::getId)
                .containsExactly(501L, 502L);
    }

    // =========================================================================
    // 16.4 Sorting & Tie-Breaking Compatibility Tests
    // =========================================================================

    @Test
    @DisplayName("16.4: Preserves explicit user-selected candidate sort (experience_desc) without re-ranking by candidate relevance score")
    void preservesExplicitCandidateSortWithoutRelevanceOverride() {
        CandidateSearchResultDto seniorLowScore = CandidateSearchResultDto.builder()
                .id(10L).fullName("Senior").experienceYears(12).skills(List.of("Python")).score(2.0d).build();
        CandidateSearchResultDto juniorHighScore = CandidateSearchResultDto.builder()
                .id(20L).fullName("Junior").experienceYears(2).headline("Java Architect").skills(List.of("Java")).score(15.0d).build();

        ValidatedSearchCriteria expDescCriteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-cand-sort")
                .sanitizedQuery("java")
                .sort("experience_desc")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("experience_desc")
                        .openSearchFieldPath("attributes.experienceYears")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(20)
                .build();

        RankedDomainResult<CandidateSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE,
                List.of(seniorLowScore, juniorHighScore),
                expDescCriteria
        );

        assertThat(result.getDiagnostics().isExplicitSortPreserved()).isTrue();
        assertThat(result.getRankedItems()).extracting(CandidateSearchResultDto::getId)
                .containsExactly(10L, 20L);
    }

    // =========================================================================
    // 16.5 Privacy & Prohibited Signal Invariance Tests
    // =========================================================================

    @Test
    @DisplayName("16.5: Confirms fullName, avatarUrl, userId, currentCompany, and demographic attributes never influence candidate relevance scores")
    void confirmsIdentityProxiesAndProhibitedAttributesNeverInfluenceScore() {
        assertThat(CandidateRankingSignal.isProhibitedAttribute("fullName")).isTrue();
        assertThat(CandidateRankingSignal.isProhibitedAttribute("avatarUrl")).isTrue();
        assertThat(CandidateRankingSignal.isProhibitedAttribute("userId")).isTrue();
        assertThat(CandidateRankingSignal.isProhibitedAttribute("currentCompany")).isTrue();
        assertThat(CandidateRankingSignal.isProhibitedAttribute("gender")).isTrue();
        assertThat(CandidateRankingSignal.isProhibitedAttribute("age")).isTrue();
        assertThat(CandidateRankingSignal.isProhibitedAttribute("ethnicity")).isTrue();

        ValidatedSearchCriteria criteria = buildCriteria("java", List.of("java"), List.of());

        // Candidate A has query term "Java" in fullName and currentCompany and a populated avatarUrl;
        // Candidate B has a different fullName, null currentCompany, and null avatarUrl,
        // but identical retrieval score, skills, headline, and location.
        CandidateSearchResultDto candA = CandidateSearchResultDto.builder()
                .id(1L)
                .userId(1001L)
                .fullName("Java Expert Person")
                .currentCompany("Java Enterprise Corp")
                .avatarUrl("https://cdn.example.com/photo1.jpg")
                .headline("Software Engineer")
                .skills(List.of("Java", "SQL"))
                .location("Bengaluru")
                .experienceYears(15)
                .score(7.5d)
                .build();

        CandidateSearchResultDto candB = CandidateSearchResultDto.builder()
                .id(2L)
                .userId(9999L)
                .fullName("Priya Nair")
                .currentCompany(null)
                .avatarUrl(null)
                .headline("Software Engineer")
                .skills(List.of("Java", "SQL"))
                .location("Bengaluru")
                .experienceYears(3)
                .score(7.5d)
                .build();

        CandidateScoreBreakdown breakdownA = candidateStrategy.evaluateCandidate(
                candA, ValidatedRelevanceScore.evaluate(7.5d, 10_000.0d), criteria
        );
        CandidateScoreBreakdown breakdownB = candidateStrategy.evaluateCandidate(
                candB, ValidatedRelevanceScore.evaluate(7.5d, 10_000.0d), criteria
        );

        assertThat(breakdownA.getCompositeScore()).isEqualTo(breakdownB.getCompositeScore()).isEqualTo(9.0d);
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
                .correlationId("corr-m26-unit")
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