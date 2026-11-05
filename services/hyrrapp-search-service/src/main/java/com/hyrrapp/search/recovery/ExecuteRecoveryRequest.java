package com.hyrrapp.search.recovery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteRecoveryRequest {

    /**
     * Pre-existing recovery plan ID. If omitted, a new plan will be created.
     */
    private String recoveryId;

    /**
     * Managed index family (required if recoveryId is omitted).
     */
    private String family;

    /**
     * Recovery scenario (default: INDEX_ACCIDENTAL_DELETION).
     */
    @Builder.Default
    private SearchRecoveryScenario scenario = SearchRecoveryScenario.INDEX_ACCIDENTAL_DELETION;

    /**
     * Keyset pagination batch size for rebuild from PostgreSQL. Default 100.
     */
    @Builder.Default
    private int batchSize = 100;

    /**
     * Maximum records to process during rebuild. Null processes all eligible records.
     */
    private Long maxRecords;

    /**
     * Maximum tolerated discrepancy percentage for consistency verification. Default 0.0%.
     */
    @Builder.Default
    private double maxDiscrepancyPercentage = 0.0;
}

