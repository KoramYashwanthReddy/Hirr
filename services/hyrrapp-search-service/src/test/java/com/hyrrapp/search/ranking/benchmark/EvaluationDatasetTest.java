package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.document.SearchEntityType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integrity and validation tests for StandardRelevanceBenchmarkDatasets (Module 31).
 */
@DisplayName("Module 31 — Evaluation Dataset Integrity and Schema Tests")
class EvaluationDatasetTest {

    @Test
    @DisplayName("Canonical dataset should contain verified queries across all supported domains")
    void shouldVerifyCanonicalDatasetIntegrity() {
        EvaluationDataset dataset = StandardRelevanceBenchmarkDatasets.canonicalDataset();

        assertThat(dataset.getDatasetVersion()).isEqualTo(StandardRelevanceBenchmarkDatasets.CANONICAL_DATASET_VERSION);
        assertThat(dataset.getQueries()).isNotEmpty();

        Set<String> queryIds = new HashSet<>();
        for (BenchmarkQuery q : dataset.getQueries()) {
            assertThat(q.getQueryId()).isNotBlank();
            assertThat(q.getQueryText()).isNotBlank();
            assertThat(q.getJudgments()).isNotEmpty();
            assertThat(queryIds.add(q.getQueryId())).as("Query ID must be unique: %s", q.getQueryId()).isTrue();

            // All judgment canonical IDs must match canonical pattern
            for (String canonicalId : q.getJudgments().keySet()) {
                assertThat(canonicalId).contains(":");
            }
        }
    }

    @Test
    @DisplayName("Should retrieve queries by specific domain and cross-domain")
    void shouldRetrieveQueriesByDomain() {
        EvaluationDataset dataset = StandardRelevanceBenchmarkDatasets.canonicalDataset();

        List<BenchmarkQuery> candidateQueries = dataset.getQueriesForDomain(SearchEntityType.CANDIDATE);
        assertThat(candidateQueries).hasSizeGreaterThanOrEqualTo(2);

        List<BenchmarkQuery> jobQueries = dataset.getQueriesForDomain(SearchEntityType.JOB);
        assertThat(jobQueries).hasSizeGreaterThanOrEqualTo(2);

        List<BenchmarkQuery> companyQueries = dataset.getQueriesForDomain(SearchEntityType.COMPANY);
        assertThat(companyQueries).hasSizeGreaterThanOrEqualTo(1);

        List<BenchmarkQuery> documentQueries = dataset.getQueriesForDomain(SearchEntityType.DOCUMENT);
        assertThat(documentQueries).hasSizeGreaterThanOrEqualTo(1);

        List<BenchmarkQuery> crossDomainQueries = dataset.getCrossDomainQueries();
        assertThat(crossDomainQueries).hasSizeGreaterThanOrEqualTo(1);
    }
}

