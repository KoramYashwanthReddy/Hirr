package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.orchestration.UniversalResultBlender;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import com.hyrrapp.search.ranking.RankedDomainResult;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.SearchRelevanceRankingEngine;
import com.hyrrapp.search.ranking.candidate.CandidateRelevanceRankingStrategy;
import com.hyrrapp.search.ranking.company.CompanyRelevanceRankingStrategy;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationService;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainResultProcessor;
import com.hyrrapp.search.ranking.document.DocumentRelevanceRankingStrategy;
import com.hyrrapp.search.ranking.job.JobRelevanceRankingStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Core relevance benchmarking and evaluation engine for HUSP (Module 31).
 *
 * <p>Executes repeatable evaluation suites against synthetic benchmark datasets, computes
 * standard IR metrics (Precision@K, Recall@K, MRR, NDCG@K, Duplicate Rate), detects regressions
 * against verified baselines, and generates structured reports.
 */
@Slf4j
@Service
public class SearchRelevanceBenchmarkEngine {

    public static final double MIN_ACCEPTABLE_MEAN_NDCG3 = 0.80d;
    public static final double MIN_ACCEPTABLE_MEAN_MRR = 0.80d;
    public static final double MAX_ACCEPTABLE_DUPLICATE_RATE = 0.00d;

    private final SearchRelevanceRankingEngine rankingEngine;
    private final CrossDomainResultProcessor crossDomainProcessor;
    private final UniversalResultBlender resultBlender;
    private final SearchRankingConfigurationService configurationService;

    private final AtomicReference<BenchmarkSuiteEvaluationReport> latestReport = new AtomicReference<>();

    @Autowired
    public SearchRelevanceBenchmarkEngine(
            SearchRelevanceRankingEngine rankingEngine,
            CrossDomainResultProcessor crossDomainProcessor,
            UniversalResultBlender resultBlender,
            @Autowired(required = false) SearchRankingConfigurationService configurationService) {

        this.rankingEngine = rankingEngine != null ? rankingEngine : buildDefaultRankingEngine();
        this.crossDomainProcessor = crossDomainProcessor != null ? crossDomainProcessor : new CrossDomainResultProcessor();
        this.resultBlender = resultBlender != null ? resultBlender : new UniversalResultBlender(this.crossDomainProcessor);
        this.configurationService = configurationService;
    }

    public SearchRelevanceBenchmarkEngine() {
        this(buildDefaultRankingEngine(), new CrossDomainResultProcessor(), new UniversalResultBlender(), null);
    }

    /**
     * Executes relevance benchmarking against the canonical HUSP evaluation dataset.
     */
    public BenchmarkSuiteEvaluationReport executeCanonicalBenchmark() {
        return evaluateDataset(StandardRelevanceBenchmarkDatasets.canonicalDataset());
    }

    /**
     * Evaluates a specific versioned evaluation dataset.
     */
    public BenchmarkSuiteEvaluationReport evaluateDataset(EvaluationDataset dataset) {
        if (dataset == null || dataset.getQueries() == null || dataset.getQueries().isEmpty()) {
            throw new IllegalArgumentException("Evaluation dataset and its queries must not be null or empty");
        }

        long startNanos = System.nanoTime();
        log.info("Starting HUSP Relevance Benchmark Evaluation [dataset={}]", dataset.getDatasetVersion());

        List<QueryResultEvaluation> evaluations = new ArrayList<>(dataset.getQueries().size());
        List<String> failedQueryIds = new ArrayList<>();

        double sumP3 = 0.0d;
        double sumP5 = 0.0d;
        double sumR3 = 0.0d;
        double sumR5 = 0.0d;
        double sumMrr = 0.0d;
        double sumNdcg3 = 0.0d;
        double sumNdcg5 = 0.0d;
        double sumDupRate = 0.0d;

        Map<String, List<QueryResultEvaluation>> domainEvaluationsMap = new LinkedHashMap<>();

        for (BenchmarkQuery query : dataset.getQueries()) {
            QueryResultEvaluation eval = evaluateQuery(query);
            evaluations.add(eval);

            String domainKey = query.getTargetDomain() != null ? query.getTargetDomain().name() : "CROSS_DOMAIN";
            domainEvaluationsMap.computeIfAbsent(domainKey, k -> new ArrayList<>()).add(eval);

            double p3 = eval.getPrecisionAtK().getOrDefault(3, 0.0d);
            double p5 = eval.getPrecisionAtK().getOrDefault(5, 0.0d);
            double r3 = eval.getRecallAtK().getOrDefault(3, 0.0d);
            double r5 = eval.getRecallAtK().getOrDefault(5, 0.0d);
            double mrr = eval.getReciprocalRank();
            double ndcg3 = eval.getNdcgAtK().getOrDefault(3, 0.0d);
            double ndcg5 = eval.getNdcgAtK().getOrDefault(5, 0.0d);
            double dupRate = eval.getDuplicateRate();

            sumP3 += p3;
            sumP5 += p5;
            sumR3 += r3;
            sumR5 += r5;
            sumMrr += mrr;
            sumNdcg3 += ndcg3;
            sumNdcg5 += ndcg5;
            sumDupRate += dupRate;

            // Regression check: Top-1 expected match or minimum NDCG@3 threshold
            boolean passed = eval.isTopResultMatchesExpected() && (ndcg3 >= 0.70d);
            if (!passed) {
                failedQueryIds.add(query.getQueryId());
            }
        }

        int totalQueries = dataset.getQueries().size();
        double meanP3 = sumP3 / totalQueries;
        double meanP5 = sumP5 / totalQueries;
        double meanR3 = sumR3 / totalQueries;
        double meanR5 = sumR5 / totalQueries;
        double meanMrr = sumMrr / totalQueries;
        double meanNdcg3 = sumNdcg3 / totalQueries;
        double meanNdcg5 = sumNdcg5 / totalQueries;
        double meanDupRate = sumDupRate / totalQueries;

        Map<String, DomainEvaluationSummary> domainSummaries = new LinkedHashMap<>();
        for (Map.Entry<String, List<QueryResultEvaluation>> entry : domainEvaluationsMap.entrySet()) {
            domainSummaries.put(entry.getKey(), computeDomainSummary(entry.getKey(), entry.getValue()));
        }

        boolean suitePassed = failedQueryIds.isEmpty()
                && meanNdcg3 >= MIN_ACCEPTABLE_MEAN_NDCG3
                && meanMrr >= MIN_ACCEPTABLE_MEAN_MRR
                && meanDupRate <= MAX_ACCEPTABLE_DUPLICATE_RATE;

        String configSummary = configurationService != null
                ? "Active version=" + configurationService.getSnapshot().getVersion()
                : "Default search ranking properties";

        BenchmarkSuiteEvaluationReport report = BenchmarkSuiteEvaluationReport.builder()
                .datasetVersion(dataset.getDatasetVersion())
                .timestamp(Instant.now())
                .executionMode("DETERMINISTIC_SYNTHETIC_EVALUATION")
                .totalQueriesEvaluated(totalQueries)
                .meanPrecisionAt3(meanP3)
                .meanPrecisionAt5(meanP5)
                .meanRecallAt3(meanR3)
                .meanRecallAt5(meanR5)
                .meanReciprocalRank(meanMrr)
                .meanNdcgAt3(meanNdcg3)
                .meanNdcgAt5(meanNdcg5)
                .meanDuplicateRate(meanDupRate)
                .domainSummaries(domainSummaries)
                .queryEvaluations(evaluations)
                .allExpectationsMet(suitePassed)
                .failedQueryIds(failedQueryIds)
                .configurationSummary(configSummary)
                .build();

        latestReport.set(report);
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        log.info("Completed HUSP Relevance Benchmark in {}ms: NDCG@3={.3f}, MRR={.3f}, Passed={}",
                elapsedMs, meanNdcg3, meanMrr, suitePassed);

        return report;
    }

    public BenchmarkSuiteEvaluationReport getLatestReport() {
        BenchmarkSuiteEvaluationReport report = latestReport.get();
        if (report == null) {
            return executeCanonicalBenchmark();
        }
        return report;
    }

    private QueryResultEvaluation evaluateQuery(BenchmarkQuery query) {
        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("benchmark-" + query.getQueryId())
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

        List<String> actualRankedIds;
        if (query.getTargetDomain() != null) {
            actualRankedIds = executeDomainQuery(query.getTargetDomain(), criteria);
        } else {
            actualRankedIds = executeCrossDomainQuery(criteria);
        }

        Map<String, RelevanceGrade> judgments = query.getJudgments();

        double p3 = RankingMetrics.precisionAtK(actualRankedIds, judgments, 3, RelevanceGrade.PARTIALLY_RELEVANT);
        double p5 = RankingMetrics.precisionAtK(actualRankedIds, judgments, 5, RelevanceGrade.PARTIALLY_RELEVANT);
        double r3 = RankingMetrics.recallAtK(actualRankedIds, judgments, 3, RelevanceGrade.PARTIALLY_RELEVANT);
        double r5 = RankingMetrics.recallAtK(actualRankedIds, judgments, 5, RelevanceGrade.PARTIALLY_RELEVANT);
        double mrr = RankingMetrics.reciprocalRank(actualRankedIds, judgments, RelevanceGrade.PARTIALLY_RELEVANT);
        double ndcg3 = RankingMetrics.ndcgAtK(actualRankedIds, judgments, 3);
        double ndcg5 = RankingMetrics.ndcgAtK(actualRankedIds, judgments, 5);
        double dupRate = RankingMetrics.duplicateRate(actualRankedIds);

        boolean topResultMatches = false;
        if (!actualRankedIds.isEmpty() && !query.getExpectedTopOrdering().isEmpty()) {
            topResultMatches = Objects.equals(actualRankedIds.get(0), query.getExpectedTopOrdering().get(0));
        }

        Map<Integer, Double> precisionMap = new LinkedHashMap<>();
        precisionMap.put(3, p3);
        precisionMap.put(5, p5);

        Map<Integer, Double> recallMap = new LinkedHashMap<>();
        recallMap.put(3, r3);
        recallMap.put(5, r5);

        Map<Integer, Double> ndcgMap = new LinkedHashMap<>();
        ndcgMap.put(3, ndcg3);
        ndcgMap.put(5, ndcg5);

        return QueryResultEvaluation.builder()
                .queryId(query.getQueryId())
                .queryText(query.getQueryText())
                .targetDomain(query.getTargetDomain() != null ? query.getTargetDomain().getCode() : "universal")
                .returnedResultIds(actualRankedIds)
                .precisionAtK(precisionMap)
                .recallAtK(recallMap)
                .reciprocalRank(mrr)
                .ndcgAtK(ndcgMap)
                .duplicateRate(dupRate)
                .topResultMatchesExpected(topResultMatches)
                .notes("Evaluated against " + judgments.size() + " relevance judgments")
                .build();
    }

    private List<String> executeDomainQuery(SearchEntityType domain, ValidatedSearchCriteria criteria) {
        return switch (domain) {
            case CANDIDATE -> {
                List<CandidateSearchResultDto> fixtures = createSyntheticCandidateFixtures();
                RankedDomainResult<CandidateSearchResultDto> res = rankingEngine.rankDomainItems(SearchEntityType.CANDIDATE, fixtures, criteria);
                yield res.getRankedItems().stream()
                        .map(c -> "candidate:" + c.getId())
                        .toList();
            }
            case JOB -> {
                List<JobSearchResultDto> fixtures = createSyntheticJobFixtures();
                RankedDomainResult<JobSearchResultDto> res = rankingEngine.rankDomainItems(SearchEntityType.JOB, fixtures, criteria);
                yield res.getRankedItems().stream()
                        .map(j -> "job:" + j.getId())
                        .toList();
            }
            case COMPANY -> {
                List<CompanySearchResultDto> fixtures = createSyntheticCompanyFixtures();
                RankedDomainResult<CompanySearchResultDto> res = rankingEngine.rankDomainItems(SearchEntityType.COMPANY, fixtures, criteria);
                yield res.getRankedItems().stream()
                        .map(c -> "company:" + c.getId())
                        .toList();
            }
            case DOCUMENT -> {
                List<DocumentSearchResultDto> fixtures = createSyntheticDocumentFixtures();
                RankedDomainResult<DocumentSearchResultDto> res = rankingEngine.rankDomainItems(SearchEntityType.DOCUMENT, fixtures, criteria);
                yield res.getRankedItems().stream()
                        .map(d -> "document:" + d.getId())
                        .toList();
            }
            default -> List.of();
        };
    }

    private List<String> executeCrossDomainQuery(ValidatedSearchCriteria criteria) {
        List<CandidateSearchResultDto> candidates = createSyntheticCandidateFixtures();
        List<JobSearchResultDto> jobs = createSyntheticJobFixtures();
        List<CompanySearchResultDto> companies = createSyntheticCompanyFixtures();
        List<DocumentSearchResultDto> documents = createSyntheticDocumentFixtures();

        RankedDomainResult<CandidateSearchResultDto> rankedCand = rankingEngine.rankDomainItems(SearchEntityType.CANDIDATE, candidates, criteria);
        RankedDomainResult<JobSearchResultDto> rankedJob = rankingEngine.rankDomainItems(SearchEntityType.JOB, jobs, criteria);
        RankedDomainResult<CompanySearchResultDto> rankedComp = rankingEngine.rankDomainItems(SearchEntityType.COMPANY, companies, criteria);
        RankedDomainResult<DocumentSearchResultDto> rankedDoc = rankingEngine.rankDomainItems(SearchEntityType.DOCUMENT, documents, criteria);

        List<UniversalSearchHitDto> allHits = new ArrayList<>();
        allHits.addAll(resultBlender.normalizeDomainItems(SearchEntityType.JOB, rankedJob.getRankedItems()));
        allHits.addAll(resultBlender.normalizeDomainItems(SearchEntityType.COMPANY, rankedComp.getRankedItems()));
        allHits.addAll(resultBlender.normalizeDomainItems(SearchEntityType.CANDIDATE, rankedCand.getRankedItems()));
        allHits.addAll(resultBlender.normalizeDomainItems(SearchEntityType.DOCUMENT, rankedDoc.getRankedItems()));

        CrossDomainResultProcessor.ProcessingResult blended = crossDomainProcessor.process(
                allHits,
                criteria.getSortOption(),
                10,
                4,
                1L
        );

        return blended.blendedHits().stream()
                .map(UniversalSearchHitDto::getCanonicalId)
                .toList();
    }

    private DomainEvaluationSummary computeDomainSummary(String domainCode, List<QueryResultEvaluation> evals) {
        if (evals == null || evals.isEmpty()) {
            return DomainEvaluationSummary.builder()
                    .domainCode(domainCode)
                    .evaluatedQueryCount(0)
                    .domainExpectationsMet(true)
                    .build();
        }

        int count = evals.size();
        double sumP3 = 0, sumP5 = 0, sumR3 = 0, sumR5 = 0, sumMrr = 0, sumNdcg3 = 0, sumNdcg5 = 0, sumDup = 0;
        boolean allPassed = true;

        for (QueryResultEvaluation eval : evals) {
            sumP3 += eval.getPrecisionAtK().getOrDefault(3, 0.0d);
            sumP5 += eval.getPrecisionAtK().getOrDefault(5, 0.0d);
            sumR3 += eval.getRecallAtK().getOrDefault(3, 0.0d);
            sumR5 += eval.getRecallAtK().getOrDefault(5, 0.0d);
            sumMrr += eval.getReciprocalRank();
            double ndcg3 = eval.getNdcgAtK().getOrDefault(3, 0.0d);
            sumNdcg3 += ndcg3;
            sumNdcg5 += eval.getNdcgAtK().getOrDefault(5, 0.0d);
            sumDup += eval.getDuplicateRate();

            if (!eval.isTopResultMatchesExpected() || ndcg3 < 0.70d) {
                allPassed = false;
            }
        }

        return DomainEvaluationSummary.builder()
                .domainCode(domainCode)
                .evaluatedQueryCount(count)
                .meanPrecisionAt3(sumP3 / count)
                .meanPrecisionAt5(sumP5 / count)
                .meanRecallAt3(sumR3 / count)
                .meanRecallAt5(sumR5 / count)
                .meanReciprocalRank(sumMrr / count)
                .meanNdcgAt3(sumNdcg3 / count)
                .meanNdcgAt5(sumNdcg5 / count)
                .meanDuplicateRate(sumDup / count)
                .domainExpectationsMet(allPassed && (sumNdcg3 / count >= MIN_ACCEPTABLE_MEAN_NDCG3))
                .build();
    }

    public List<CandidateSearchResultDto> createSyntheticCandidateFixtures() {
        return List.of(
                CandidateSearchResultDto.builder()
                        .id(101L)
                        .headline("Senior Java Spring Architect")
                        .skills(List.of("Java", "Spring", "Microservices", "Kubernetes", "AWS"))
                        .location("San Francisco, CA")
                        .score(2.8d)
                        .build(),
                CandidateSearchResultDto.builder()
                        .id(102L)
                        .headline("Backend Developer")
                        .skills(List.of("Java", "SQL"))
                        .location("Austin, TX")
                        .score(2.0d)
                        .build(),
                CandidateSearchResultDto.builder()
                        .id(103L)
                        .headline("Graphic Designer")
                        .skills(List.of("Photoshop", "Illustrator"))
                        .location("New York, NY")
                        .score(1.0d)
                        .build(),
                CandidateSearchResultDto.builder()
                        .id(104L)
                        .headline("Principal Frontend React Developer")
                        .skills(List.of("React", "TypeScript", "Next.js", "Redux"))
                        .location("Seattle, WA")
                        .score(2.9d)
                        .build(),
                CandidateSearchResultDto.builder()
                        .id(105L)
                        .headline("Web Developer")
                        .skills(List.of("JavaScript", "HTML", "CSS"))
                        .location("Denver, CO")
                        .score(1.8d)
                        .build()
        );
    }

    public List<JobSearchResultDto> createSyntheticJobFixtures() {
        return List.of(
                JobSearchResultDto.builder()
                        .id(201L)
                        .title("Staff Backend Engineer")
                        .skills(List.of("Java", "Spring", "Kubernetes", "Cloud"))
                        .department("Platform Engineering")
                        .status("ACTIVE")
                        .score(3.0d)
                        .build(),
                JobSearchResultDto.builder()
                        .id(202L)
                        .title("Software Engineer")
                        .skills(List.of("Java"))
                        .department("Engineering")
                        .status("ACTIVE")
                        .score(2.1d)
                        .build(),
                JobSearchResultDto.builder()
                        .id(203L)
                        .title("Marketing Specialist")
                        .skills(List.of("SEO", "Content"))
                        .department("Marketing")
                        .status("ACTIVE")
                        .score(1.0d)
                        .build(),
                JobSearchResultDto.builder()
                        .id(204L)
                        .title("Data Platform Lead")
                        .skills(List.of("Kafka", "Spark", "Python", "Data"))
                        .department("Data Platform")
                        .status("ACTIVE")
                        .score(3.2d)
                        .build(),
                JobSearchResultDto.builder()
                        .id(205L)
                        .title("Staff Backend Engineer - Deprecated")
                        .skills(List.of("Java", "Spring"))
                        .department("Platform")
                        .status("CLOSED") // Inactive
                        .score(2.5d)
                        .build(),
                JobSearchResultDto.builder()
                        .id(206L)
                        .title("Data Analyst")
                        .skills(List.of("SQL", "Data"))
                        .department("Analytics")
                        .status("ACTIVE")
                        .score(2.0d)
                        .build()
        );
    }

    public List<CompanySearchResultDto> createSyntheticCompanyFixtures() {
        return List.of(
                CompanySearchResultDto.builder()
                        .id(301L)
                        .name("Apex Financial Technologies")
                        .industry("Fintech")
                        .location("New York, NY")
                        .description("Leading cloud financial services and investment platform")
                        .status("ACTIVE")
                        .score(3.5d)
                        .build(),
                CompanySearchResultDto.builder()
                        .id(302L)
                        .name("Apex Health Solutions")
                        .industry("Healthcare")
                        .location("Boston, MA")
                        .description("Digital medical devices and patient tracking")
                        .status("ACTIVE")
                        .score(2.2d)
                        .build(),
                CompanySearchResultDto.builder()
                        .id(303L)
                        .name("Zeta Logistics")
                        .industry("Transportation")
                        .location("Chicago, IL")
                        .description("Global freight forwarding and supply chain management")
                        .status("ACTIVE")
                        .score(1.1d)
                        .build()
        );
    }

    public List<DocumentSearchResultDto> createSyntheticDocumentFixtures() {
        return List.of(
                DocumentSearchResultDto.builder()
                        .id(401L)
                        .title("Recruitment Policy Guidelines")
                        .documentCategory("Policy")
                        .originalFilename("recruitment_policy_2026.pdf")
                        .companyId(1L)
                        .isActive(true)
                        .score(3.0d)
                        .build(),
                DocumentSearchResultDto.builder()
                        .id(402L)
                        .title("Employee Handbook")
                        .documentCategory("General")
                        .originalFilename("employee_handbook.pdf")
                        .companyId(1L)
                        .isActive(true)
                        .score(2.0d)
                        .build(),
                DocumentSearchResultDto.builder()
                        .id(403L)
                        .title("Vendor Invoices")
                        .documentCategory("Finance")
                        .originalFilename("invoices_q3.pdf")
                        .companyId(1L)
                        .isActive(true)
                        .score(1.0d)
                        .build(),
                DocumentSearchResultDto.builder()
                        .id(405L)
                        .title("Confidential Recruitment Notes")
                        .documentCategory("Policy")
                        .originalFilename("recruitment_notes.pdf")
                        .companyId(99L)
                        .isActive(true)
                        .score(2.5d)
                        .build()
        );
    }

    private static SearchRelevanceRankingEngine buildDefaultRankingEngine() {
        SearchRankingProperties props = new SearchRankingProperties();
        return new SearchRelevanceRankingEngine(
                props,
                List.of(
                        new CandidateRelevanceRankingStrategy(),
                        new JobRelevanceRankingStrategy(),
                        new CompanyRelevanceRankingStrategy(),
                        new DocumentRelevanceRankingStrategy()
                ),
                null
        );
    }
}
