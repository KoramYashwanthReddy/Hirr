package com.hyrrapp.search.migration;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Consistency validation report comparing PostgreSQL source projections against OpenSearch index (Module 51 Scope F).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchIndexConsistencyReport {

    private String migrationId;
    private IndexFamily family;
    private String sourceStore;
    private String targetPhysicalIndex;
    private long sourceRecordCount;
    private long targetIndexedCount;
    private long discrepancyCount;
    private double discrepancyPercentage;
    private boolean passed;

    @Builder.Default
    private List<String> discrepancies = new ArrayList<>();

    @Builder.Default
    private LocalDateTime verifiedAt = LocalDateTime.now();

    public void addDiscrepancy(String message) {
        if (discrepancies == null) {
            discrepancies = new ArrayList<>();
        }
        discrepancies.add(message);
    }
}

