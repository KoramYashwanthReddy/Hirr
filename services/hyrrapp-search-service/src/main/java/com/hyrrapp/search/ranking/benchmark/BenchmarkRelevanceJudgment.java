package com.hyrrapp.search.ranking.benchmark;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Explicit, documented relevance judgment associating a benchmark query with a candidate result (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BenchmarkRelevanceJudgment {

    private String queryId;
    private String canonicalId;
    private RelevanceGrade grade;
    private String rationale;

    public static BenchmarkRelevanceJudgment of(String canonicalId, RelevanceGrade grade, String rationale) {
        return BenchmarkRelevanceJudgment.builder()
                .canonicalId(canonicalId)
                .grade(grade)
                .rationale(rationale)
                .build();
    }
}
