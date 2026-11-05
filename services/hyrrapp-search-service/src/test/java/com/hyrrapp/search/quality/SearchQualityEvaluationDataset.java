package com.hyrrapp.search.quality;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.ranking.benchmark.BenchmarkQuery;
import com.hyrrapp.search.ranking.benchmark.EvaluationDataset;
import com.hyrrapp.search.ranking.benchmark.RelevanceGrade;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Module 47 — Comprehensive Synthetic Evaluation Dataset & Relevance Judgments.
 *
 * <p>Provides deterministic, human-authored relevance judgments grounded in synthetic fixtures
 * covering exact title matches, partial matches, multi-field matches, skill queries, synonyms,
 * typographical errors with recovery, out-of-vocabulary negative queries, and cross-domain blends.
 * Never includes real personal data or confidential production records.
 */
public final class SearchQualityEvaluationDataset {

    public static final String DATASET_VERSION = "HUSP_QUALITY_EVAL_V47";

    private SearchQualityEvaluationDataset() {
        // Utility class
    }

    public static EvaluationDataset getDataset() {
        return EvaluationDataset.builder()
                .datasetVersion(DATASET_VERSION)
                .description("HUSP Module 47 Ground-Truth Relevance Benchmark Dataset")
                .queries(List.of(
                        // 1. Exact Title Matches (Job)
                        buildQuery(
                                "Q01_EXACT_TITLE_BACKEND",
                                "Staff Backend Engineer",
                                SearchEntityType.JOB,
                                "Exact title search for Staff Backend Engineer",
                                Map.of(
                                        "job:201", RelevanceGrade.HIGHLY_RELEVANT,
                                        "job:202", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "job:203", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("job:201", "job:202")
                        ),

                        // 2. Exact Title Matches (Data Platform)
                        buildQuery(
                                "Q02_DATA_PLATFORM_LEAD",
                                "Data Platform Lead",
                                SearchEntityType.JOB,
                                "Data platform engineering job search",
                                Map.of(
                                        "job:204", RelevanceGrade.HIGHLY_RELEVANT,
                                        "job:206", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "job:201", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("job:204", "job:206")
                        ),

                        // 3. Skill & Architecture Query (Candidate)
                        buildQuery(
                                "Q03_CAND_JAVA_SPRING",
                                "Java Spring Architect",
                                SearchEntityType.CANDIDATE,
                                "Candidate talent search for Senior Java/Spring architect",
                                Map.of(
                                        "candidate:101", RelevanceGrade.HIGHLY_RELEVANT,
                                        "candidate:102", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "candidate:103", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("candidate:101", "candidate:102")
                        ),

                        // 4. Frontend Skill Query (Candidate)
                        buildQuery(
                                "Q04_CAND_REACT_FRONTEND",
                                "React Frontend Developer",
                                SearchEntityType.CANDIDATE,
                                "Frontend React specialist search",
                                Map.of(
                                        "candidate:104", RelevanceGrade.HIGHLY_RELEVANT,
                                        "candidate:105", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "candidate:101", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("candidate:104", "candidate:105")
                        ),

                        // 5. Corporate Brand Query (Company)
                        buildQuery(
                                "Q05_COMP_APEX_FINTECH",
                                "Apex Financial Technologies",
                                SearchEntityType.COMPANY,
                                "Exact corporate brand search",
                                Map.of(
                                        "company:301", RelevanceGrade.HIGHLY_RELEVANT,
                                        "company:302", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "company:303", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("company:301", "company:302")
                        ),

                        // 6. Policy Content Query (Document)
                        buildQuery(
                                "Q06_DOC_POLICY_GUIDELINES",
                                "Recruitment Policy Guidelines",
                                SearchEntityType.DOCUMENT,
                                "Authorized internal recruitment policy search",
                                Map.of(
                                        "document:401", RelevanceGrade.HIGHLY_RELEVANT,
                                        "document:402", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "document:403", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("document:401", "document:402")
                        ),

                        // 7. Multi-Skill Infrastructure Query (Job)
                        buildQuery(
                                "Q07_JOB_KUBERNETES_CLOUD",
                                "Kubernetes Cloud Infrastructure",
                                SearchEntityType.JOB,
                                "Multi-skill query targeting cloud infrastructure",
                                Map.of(
                                        "job:201", RelevanceGrade.HIGHLY_RELEVANT,
                                        "job:204", RelevanceGrade.PARTIALLY_RELEVANT
                                ),
                                List.of("job:201", "job:204")
                        ),

                        // 8. Typo Query with Recovery (Job)
                        buildQuery(
                                "Q08_JOB_TYPO_STFF_BACKND",
                                "Stff Backnd Enginr",
                                SearchEntityType.JOB,
                                "Query containing multiple character typos",
                                Map.of(
                                        "job:201", RelevanceGrade.HIGHLY_RELEVANT,
                                        "job:202", RelevanceGrade.PARTIALLY_RELEVANT
                                ),
                                List.of("job:201", "job:202")
                        ),

                        // 9. Negative / Zero-Result Query (Out-of-Vocabulary)
                        buildQuery(
                                "Q09_ZERO_RESULT_OUT_OF_VOCAB",
                                "Astronaut Quantum Marine Biologist 9999",
                                SearchEntityType.JOB,
                                "Out-of-vocabulary query expected to return zero results safely",
                                Map.of(),
                                List.of()
                        ),

                        // 10. Universal Cross-Domain Search
                        buildQuery(
                                "Q10_UNIVERSAL_CLOUD_ENGINEERING",
                                "Cloud Engineering",
                                null,
                                "Universal search matching jobs, candidates, and companies",
                                Map.of(
                                        "job:201", RelevanceGrade.HIGHLY_RELEVANT,
                                        "company:301", RelevanceGrade.HIGHLY_RELEVANT,
                                        "candidate:101", RelevanceGrade.HIGHLY_RELEVANT
                                ),
                                List.of("job:201", "company:301", "candidate:101")
                        )
                ))
                .build();
    }

    private static BenchmarkQuery buildQuery(
            String queryId,
            String queryText,
            SearchEntityType domain,
            String description,
            Map<String, RelevanceGrade> judgments,
            List<String> expectedOrdering) {

        return BenchmarkQuery.builder()
                .queryId(queryId)
                .queryText(queryText)
                .targetDomain(domain)
                .description(description)
                .judgments(new LinkedHashMap<>(judgments))
                .expectedTopOrdering(List.copyOf(expectedOrdering))
                .build();
    }
}
