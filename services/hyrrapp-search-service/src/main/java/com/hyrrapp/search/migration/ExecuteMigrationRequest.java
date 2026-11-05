package com.hyrrapp.search.migration;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteMigrationRequest {

    /**
     * Optional migration plan ID to execute. If omitted, a new plan will be created.
     */
    private String migrationId;

    /**
     * Index family (required if migrationId is omitted).
     */
    private String family;

    /**
     * Target schema version (defaults to current + 1 if null).
     */
    private Integer targetSchemaVersion;

    /**
     * Keyset pagination batch size for backfill. Default 100.
     */
    @Builder.Default
    private int batchSize = 100;

    /**
     * Optional record processing limit.
     */
    private Long maxRecords;

    /**
     * Maximum tolerated discrepancy percentage for consistency verification. Default 0.0%.
     */
    @Builder.Default
    private double maxDiscrepancyPercentage = 0.0;
}

