package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Standard query specification for reproducible relevance evaluation (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BenchmarkQuery {

    private String queryId;
    private String queryText;
    private SearchEntityType targetDomain;
    private String description;

    @Builder.Default
    private Map<String, RelevanceGrade> judgments = new LinkedHashMap<>();

    @Builder.Default
    private List<String> expectedTopOrdering = List.of();

    public RelevanceGrade getGrade(String canonicalId) {
        if (canonicalId == null || judgments == null) {
            return RelevanceGrade.IRRELEVANT;
        }
        return judgments.getOrDefault(canonicalId, RelevanceGrade.IRRELEVANT);
    }

    public int getRelevantItemCount(RelevanceGrade minGrade) {
        if (judgments == null || judgments.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (RelevanceGrade grade : judgments.values()) {
            if (grade != null && grade.isRelevantAtLeast(minGrade)) {
                count++;
            }
        }
        return count;
    }
}

