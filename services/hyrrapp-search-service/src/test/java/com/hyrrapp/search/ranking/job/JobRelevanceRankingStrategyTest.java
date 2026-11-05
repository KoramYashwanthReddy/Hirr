package com.hyrrapp.search.ranking.job;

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
import com.hyrrapp.search.ranking.candidate.CandidateRelevanceRankingStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprehensive unit test suite for Module 27 — Job and Recruitment Relevance Ranking.
 *
 * <p>Covers:
 * <ul>
 *   <li>9.1 Strategy registration and isolation from candidate, company, and document strategies</li>
 *   <li>9.1 Query-to-job relevance scoring across title, required skills, contextual attributes, and description</li>
 *   <li>9.1 Missing optional fields, missing/invalid scores, and non-ACTIVE job lifecycle guards</li>
 *   <li>9.2 Explicit user-selected sorting precedence and deterministic tie-breaking</li>
 *   <li>9.3 Commercial neutrality, privacy, and non-relevance field invariance</li>
 * </ul>
 */
class JobRelevanceRankingStrategyTest {

    private JobRelevanceRankingStrategy jobStrategy;
    private CandidateRelevanceRankingStrategy candidateStrategy;
    private SearchRelevanceRankingEngine rankingEngine;

    @BeforeEach
    void setUp() {
        jobStrategy = new JobRelevanceRankingStrategy();
        candidateStrategy = new CandidateRelevanceRankingStrategy();
        rankingEngine = new SearchRelevanceRankingEngine(
                new SearchRankingProperties(),
                List.of(candidateStrategy, jobStrategy)
        );
    }

    // =========================================================================
    // 9.1 Strategy Registration & Domain Isolation Tests
    // =========================================================================

    @Test
    @DisplayName("9.1: Selects JobRelevanceRankingStrategy for JOB, preserves CandidateRelevanceRankingStrategy for CANDIDATE, and leaves COMPANY and DOCUMENT on baseline")
    void selectsJobStrategyOnlyForJobDomainAndPreservesOtherDomainStrategies() {
        assertThat(jobStrategy.getSupportedEntityType()).isEqualTo(SearchEntityType.JOB);
        assertThat(jobStrategy.getPolicyId()).isEqualTo("JOB_QUERY_RELEVANCE_V1");
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.JOB)).contains(jobStrategy);
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.CANDIDATE)).contains(candidateStrategy);
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.COMPANY)).isEmpty();
        assertThat(rankingEngine.getRegisteredStrategy(SearchEntityType.DOCUMENT)).isEmpty();

        ValidatedSearchCriteria criteria = buildCriteria("java backend", List.of("java", "backend"), List.of());

        RankedDomainResult<JobSearchResultDto> jobResult = rankingEngine.rankDomainItems(
                SearchEntityType.JOB,
                List.of(JobSearchResultDto.builder().id(10L).title("Java Backend Engineer").status("ACTIVE").score(6.0).build()),
                criteria
        );
        assertThat(jobResult.getPolicyId()).isEqualTo(JobRelevanceRankingStrategy.POLICY_ID);

        RankedDomainResult<CandidateSearchResultDto> candResult = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE,
                List.of(CandidateSearchResultDto.builder().id(20L).fullName("Cand").headline("Java Backend").score(6.0).build()),
                criteria
        );
        assertThat(candResult.getPolicyId()).isEqualTo(CandidateRelevanceRankingStrategy.POLICY_ID);

        RankedDomainResult<CompanySearchResultDto> compResult = rankingEngine.rankDomainItems(
                SearchEntityType.COMPANY,
                List.of(CompanySearchResultDto.builder().id(30L).name("Java Corp").score(6.0).build()),
                criteria
        );
        assertThat(compResult.getPolicyId()).isEqualTo(SearchRankingProperties.DEFAULT_BASELINE_POLICY_ID);

        RankedDomainResult<DocumentSearchResultDto> docResult = rankingEngine.rankDomainItems(
                SearchEntityType.DOCUMENT,
                List.of(DocumentSearchResultDto.builder().id(40L).title("Spec").score(6.0).build()),
                criteria
        );
        assertThat(docResult.getPolicyId()).isEqualTo(SearchRankingProperties.DEFAULT_BASELINE_POLICY_ID);
    }

    // =========================================================================
    // 9.1 Query-to-Job Relevance Scoring & Match Tier Tests
    // =========================================================================

    @Test
    @DisplayName("9.1: Evaluates composite query-to-job score from base score, title (+2.50 phrase / +1.00 token), skills (+1.50 primary / +0.75 synonym), contextual attributes (+0.75 dept / +0.50 loc-mode), and description (+0.50)")
    void evaluatesDocumentedJobCompositeScoreAndClassifiesMatchTiers() {
        ValidatedSearchCriteria criteria = buildCriteria(
                "java platform remote",
                List.of("java", "platform", "remote"),
                List.of("spring")
        );

        // Job 1: Strong match
        // - Title "Java Platform Engineer" matches 2 tokens ("java", "platform") -> +2.00
        // - Skills ["Java", "Spring", "Kafka"] matches primary "java" (+1.50) + synonym "spring" (+0.75) -> +2.25
        // - Department "Platform Engineering" matches "platform" (+0.75) + workMode "REMOTE" matches "remote" (+0.50) -> +1.25
        // - Description "Build distributed java services" matches "java" -> +0.50
        // Total boost = 2.00 + 2.25 + 1.25 + 0.50 = 6.00; Base = 8.00 -> Composite = 14.00
        JobSearchResultDto strongJob = JobSearchResultDto.builder()
                .id(101L)
                .title("Java Platform Engineer")
                .skills(List.of("Java", "Spring", "Kafka"))
                .department("Platform Engineering")
                .workMode("REMOTE")
                .location("Bengaluru")
                .description("Build distributed java services")
                .status("ACTIVE")
                .score(8.0d)
                .build();

        JobScoreBreakdown strongBreakdown = jobStrategy.evaluateJob(
                strongJob, ValidatedRelevanceScore.evaluate(8.0d, 10_000.0d), criteria
        );
        assertThat(strongBreakdown.getTitleMatchBoost()).isEqualTo(2.00d);
        assertThat(strongBreakdown.getSkillMatchBoost()).isEqualTo(2.25d);
        assertThat(strongBreakdown.getContextualAlignmentBoost()).isEqualTo(1.25d);
        assertThat(strongBreakdown.getDescriptionMatchBoost()).isEqualTo(0.50d);
        assertThat(strongBreakdown.getCompositeScore()).isEqualTo(14.00d);
        assertThat(strongBreakdown.getMatchQualityTier()).isEqualTo(JobMatchQualityTier.STRONG_QUERY_MATCH);

        // Job 2: Partial match (only matches 1 title token "platform" +1.00 and workMode "REMOTE" +0.50) -> Base 8.50 + 1.50 = 10.00
        JobSearchResultDto partialJob = JobSearchResultDto.builder()
                .id(102L)
                .title("Cloud Platform Specialist")
                .skills(List.of("AWS", "Terraform"))
                .department("Infrastructure")
                .workMode("REMOTE")
                .status("ACTIVE")
                .score(8.5d)
                .build();

        JobScoreBreakdown partialBreakdown = jobStrategy.evaluateJob(
                partialJob, ValidatedRelevanceScore.evaluate(8.5d, 10_000.0d), criteria
        );
        assertThat(partialBreakdown.getTitleMatchBoost()).isEqualTo(1.00d);
        assertThat(partialBreakdown.getSkillMatchBoost()).isEqualTo(0.0d);
        assertThat(partialBreakdown.getContextualAlignmentBoost()).isEqualTo(0.50d);
        assertThat(partialBreakdown.getCompositeScore()).isEqualTo(10.00d);
        assertThat(partialBreakdown.getMatchQualityTier()).isEqualTo(JobMatchQualityTier.PARTIAL_QUERY_MATCH);

        // Job 3: Weak/broad match (Base 7.00, no structured boosts) -> Composite 7.00
        JobSearchResultDto weakJob = JobSearchResultDto.builder()
                .id(103L)
                .title("Software Developer")
                .skills(List.of("Python"))
                .workMode("ONSITE")
                .status("ACTIVE")
                .score(7.0d)
                .build();

        JobScoreBreakdown weakBreakdown = jobStrategy.evaluateJob(
                weakJob, ValidatedRelevanceScore.evaluate(7.0d, 10_000.0d), criteria
        );
        assertThat(weakBreakdown.getCompositeScore()).isEqualTo(7.00d);
        assertThat(weakBreakdown.getMatchQualityTier()).isEqualTo(JobMatchQualityTier.WEAK_OR_BROAD_MATCH);

        RankedDomainResult<JobSearchResultDto> ranked = rankingEngine.rankDomainItems(
                SearchEntityType.JOB,
                List.of(partialJob, weakJob, strongJob),
                criteria
        );
        assertThat(ranked.getRankedItems())
                .extracting(JobSearchResultDto::getId)
                .containsExactly(101L, 102L, 103L);
    }

    // =========================================================================
    // 9.1 Missing Fields, Invalid Scores & Lifecycle Guard Tests
    // =========================================================================

    @Test
    @DisplayName("9.1 & 6.1: Handles missing optional fields safely, never fabricates missing/invalid scores, and prevents non-ACTIVE jobs from receiving relevance scores")
    void handlesMissingFieldsInvalidScoresAndNonActiveLifecycleSafely() {
        ValidatedSearchCriteria criteria = buildCriteria("kubernetes", List.of("kubernetes"), List.of());

        JobSearchResultDto sparseActiveJob = JobSearchResultDto.builder()
                .id(10L)
                .title(null)
                .skills(null)
                .department(null)
                .location(null)
                .description(null)
                .status("ACTIVE")
                .score(5.5d)
                .build();

        JobSearchResultDto closedHighMatchJob = JobSearchResultDto.builder()
                .id(20L)
                .title("Kubernetes Lead Architect")
                .skills(List.of("Kubernetes"))
                .status("CLOSED")
                .score(50.0d)
                .build();

        JobSearchResultDto missingScoreJob = JobSearchResultDto.builder()
                .id(30L)
                .title("Kubernetes Engineer")
                .skills(List.of("Kubernetes"))
                .status("ACTIVE")
                .score(null)
                .build();

        JobSearchResultDto nanScoreJob = JobSearchResultDto.builder()
                .id(40L)
                .title("Kubernetes Specialist")
                .skills(List.of("Kubernetes"))
                .status("ACTIVE")
                .score(Double.NaN)
                .build();

        RankedDomainResult<JobSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.JOB,
                List.of(closedHighMatchJob, missingScoreJob, nanScoreJob, sparseActiveJob),
                criteria
        );

        // Sparse ACTIVE job with valid score (10L) comes FIRST; CLOSED (20L), missing (30L), and NaN (40L) have null scores and follow in retrieval order
        assertThat(result.getRankedItems())
                .extracting(JobSearchResultDto::getId)
                .containsExactly(10L, 20L, 30L, 40L);
        assertThat(result.getRankedItems().get(0).getScore()).isEqualTo(5.5d);
        assertThat(result.getRankedItems().get(1).getScore()).isNull();
        assertThat(result.getRankedItems().get(2).getScore()).isNull();
        assertThat(result.getRankedItems().get(3).getScore()).isNull();
    }

    // =========================================================================
    // 9.2 Explicit Sorting & Tie-Breaking Compatibility Tests
    // =========================================================================

    @Test
    @DisplayName("9.2: Preserves explicit user-selected job sort (date_desc / salary_desc) without overriding with relevance ranking")
    void preservesExplicitJobSortOrderWithoutRelevanceOverride() {
        JobSearchResultDto newerLowRelevance = JobSearchResultDto.builder()
                .id(10L)
                .title("General Engineer")
                .postedAt(LocalDateTime.now())
                .status("ACTIVE")
                .score(2.0d)
                .build();
        JobSearchResultDto olderHighRelevance = JobSearchResultDto.builder()
                .id(20L)
                .title("Senior Kubernetes Architect")
                .skills(List.of("Kubernetes"))
                .postedAt(LocalDateTime.now().minusDays(10))
                .status("ACTIVE")
                .score(18.0d)
                .build();

        ValidatedSearchCriteria dateDescCriteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-job-date-sort")
                .sanitizedQuery("kubernetes")
                .sort("date_desc")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("date_desc")
                        .openSearchFieldPath("sourceUpdatedAt")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(20)
                .build();

        RankedDomainResult<JobSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.JOB,
                List.of(newerLowRelevance, olderHighRelevance),
                dateDescCriteria
        );

        assertThat(result.getDiagnostics().isExplicitSortPreserved()).isTrue();
        assertThat(result.getRankedItems())
                .extracting(JobSearchResultDto::getId)
                .containsExactly(10L, 20L);
    }

    // =========================================================================
    // 9.3 Commercial Neutrality & Non-Relevance Field Invariance Tests
    // =========================================================================

    @Test
    @DisplayName("9.3 & 7.1: Confirms salary, companyName, easyApply, applicantCount, postedAt, and commercial promotion signals never influence query-to-job relevance score")
    void confirmsCommercialAndNonRelevanceFieldsNeverInfluenceJobScore() {
        assertThat(JobRankingSignal.isProhibitedOrUnsupportedSignal("subscriptionTier")).isTrue();
        assertThat(JobRankingSignal.isProhibitedOrUnsupportedSignal("paidPromotion")).isTrue();
        assertThat(JobRankingSignal.isProhibitedOrUnsupportedSignal("sponsoredBoost")).isTrue();
        assertThat(JobRankingSignal.isProhibitedOrUnsupportedSignal("candidateId")).isTrue();
        assertThat(JobRankingSignal.isNonRelevanceSortOrFilterField("salaryMax")).isTrue();
        assertThat(JobRankingSignal.isNonRelevanceSortOrFilterField("applicantCount")).isTrue();
        assertThat(JobRankingSignal.isNonRelevanceSortOrFilterField("easyApply")).isTrue();
        assertThat(JobRankingSignal.isNonRelevanceSortOrFilterField("companyName")).isTrue();

        ValidatedSearchCriteria criteria = buildCriteria("java", List.of("java"), List.of());

        // Job A has high salary, high applicant count, easyApply=true, recent postedAt, and "Java" in companyName
        JobSearchResultDto jobA = JobSearchResultDto.builder()
                .id(1L)
                .title("Backend Developer")
                .companyName("Java Mega Enterprise Inc")
                .companyId(500L)
                .skills(List.of("Java", "SQL"))
                .department("Core")
                .location("Pune")
                .salaryMin(300_000)
                .salaryMax(450_000)
                .easyApply(true)
                .applicantCount(950)
                .postedAt(LocalDateTime.now())
                .status("ACTIVE")
                .score(7.0d)
                .build();

        // Job B has low salary, zero applicants, easyApply=false, older postedAt, and different companyName,
        // but identical query-to-job signals (title, skills, department, location, score)
        JobSearchResultDto jobB = JobSearchResultDto.builder()
                .id(2L)
                .title("Backend Developer")
                .companyName("Startup Labs")
                .companyId(501L)
                .skills(List.of("Java", "SQL"))
                .department("Core")
                .location("Pune")
                .salaryMin(60_000)
                .salaryMax(80_000)
                .easyApply(false)
                .applicantCount(0)
                .postedAt(LocalDateTime.now().minusDays(60))
                .status("ACTIVE")
                .score(7.0d)
                .build();

        JobScoreBreakdown breakdownA = jobStrategy.evaluateJob(
                jobA, ValidatedRelevanceScore.evaluate(7.0d, 10_000.0d), criteria
        );
        JobScoreBreakdown breakdownB = jobStrategy.evaluateJob(
                jobB, ValidatedRelevanceScore.evaluate(7.0d, 10_000.0d), criteria
        );

        assertThat(breakdownA.getCompositeScore()).isEqualTo(breakdownB.getCompositeScore()).isEqualTo(8.50d);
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
                .correlationId("corr-m27-unit")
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

