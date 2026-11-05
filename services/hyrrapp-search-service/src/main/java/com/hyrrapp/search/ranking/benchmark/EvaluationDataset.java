package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Optional;

/**
 * Deterministic, version-controlled collection of benchmark evaluation queries and judgments (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationDataset {

    private String datasetVersion;
    private String description;
    private List<BenchmarkQuery> queries;

    public Optional<BenchmarkQuery> findQuery(String queryId) {
        if (queryId == null || queries == null) {
            return Optional.empty();
        }
        return queries.stream()
                .filter(q -> queryId.equalsIgnoreCase(q.getQueryId()))
                .findFirst();
    }

    public List<BenchmarkQuery> getQueriesForDomain(SearchEntityType domain) {
        if (queries == null) {
            return List.of();
        }
        return queries.stream()
                .filter(q -> q.getTargetDomain() == domain)
                .toList();
    }

    public List<BenchmarkQuery> getCrossDomainQueries() {
        if (queries == null) {
            return List.of();
        }
        return queries.stream()
                .filter(q -> q.getTargetDomain() == null)
                .toList();
    }
}

