package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.document.SearchEntityType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Standard, version-controlled synthetic relevance evaluation dataset (Module 31).
 *
 * <p>All benchmark queries and relevance judgments are strictly grounded in synthetic test
 * fixtures, approved domain fields, and verifiable search behaviors. Real candidate PII,
 * confidential employer records, and production documents are never included.
 */
public final class StandardRelevanceBenchmarkDatasets {

    public static final String CANONICAL_DATASET_VERSION = "HUSP_EVAL_DATASET_V1";

    private StandardRelevanceBenchmarkDatasets() {
        // Utility class
    }

    /**
     * Returns the canonical HUSP benchmark evaluation dataset.
     */
    public static EvaluationDataset canonicalDataset() {
        return EvaluationDataset.builder()
                .datasetVersion(CANONICAL_DATASET_VERSION)
                .description("Canonical HUSP multi-domain ranking evaluation dataset containing verified ground-truth judgments")
                .queries(List.of(
                        // Candidate Domain Queries
                        buildQuery(
                                "CAND_01_JAVA_SPRING",
                                "java spring architect",
                                SearchEntityType.CANDIDATE,
                                "Senior Java/Spring engineering candidate search",
                                Map.of(
                                        "candidate:101", RelevanceGrade.HIGHLY_RELEVANT,
                                        "candidate:102", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "candidate:103", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("candidate:101", "candidate:102")
                        ),
                        buildQuery(
                                "CAND_02_REACT_FRONTEND",
                                "react frontend developer",
                                SearchEntityType.CANDIDATE,
                                "Frontend React specialist search",
                                Map.of(
                                        "candidate:104", RelevanceGrade.HIGHLY_RELEVANT,
                                        "candidate:105", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "candidate:101", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("candidate:104", "candidate:105")
                        ),

                        // Job Domain Queries
                        buildQuery(
                                "JOB_01_STAFF_BACKEND",
                                "staff backend engineer",
                                SearchEntityType.JOB,
                                "Staff backend job requisition search",
                                Map.of(
                                        "job:201", RelevanceGrade.HIGHLY_RELEVANT,
                                        "job:202", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "job:203", RelevanceGrade.IRRELEVANT,
                                        "job:205", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("job:201", "job:202")
                        ),
                        buildQuery(
                                "JOB_02_DATA_PLATFORM",
                                "data platform lead",
                                SearchEntityType.JOB,
                                "Data platform engineering job search",
                                Map.of(
                                        "job:204", RelevanceGrade.HIGHLY_RELEVANT,
                                        "job:206", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "job:201", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("job:204", "job:206")
                        ),

                        // Company Domain Queries
                        buildQuery(
                                "COMP_01_FINTECH",
                                "apex financial technologies",
                                SearchEntityType.COMPANY,
                                "Exact financial technology company search",
                                Map.of(
                                        "company:301", RelevanceGrade.HIGHLY_RELEVANT,
                                        "company:302", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "company:303", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("company:301", "company:302")
                        ),

                        // Document Domain Queries
                        buildQuery(
                                "DOC_01_OFFER_POLICY",
                                "recruitment policy guidelines",
                                SearchEntityType.DOCUMENT,
                                "Authorized recruitment policy content search",
                                Map.of(
                                        "document:401", RelevanceGrade.HIGHLY_RELEVANT,
                                        "document:402", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "document:403", RelevanceGrade.IRRELEVANT,
                                        "document:405", RelevanceGrade.IRRELEVANT
                                ),
                                List.of("document:401", "document:402")
                        ),

                        // Cross-Domain Multi-Entity Query
                        buildQuery(
                                "UNIVERSAL_01_CLOUD_INFRA",
                                "cloud infrastructure kubernetes",
                                null,
                                "Cross-domain query matching across jobs, companies, candidates, and documents",
                                Map.of(
                                        "job:201", RelevanceGrade.HIGHLY_RELEVANT,
                                        "candidate:101", RelevanceGrade.HIGHLY_RELEVANT,
                                        "company:301", RelevanceGrade.PARTIALLY_RELEVANT,
                                        "document:401", RelevanceGrade.PARTIALLY_RELEVANT
                                ),
                                List.of("job:201", "company:301", "candidate:101", "document:401")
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

