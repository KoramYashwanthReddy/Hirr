package com.hyrrapp.search.backfill;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.*;

/**
 * Parameters guiding historical backfill execution.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackfillBatchRequest {

    /**
     * Target index family domain to backfill. If null, all registered domains are processed sequentially.
     */
    private IndexFamily domain;

    /**
     * Keyset pagination batch size. Default 100.
     */
    @Builder.Default
    private int batchSize = 100;

    /**
     * Optional upper limit on records processed per domain. Null means process until source is exhausted.
     */
    private Long maxRecords;

    /**
     * Optional explicit starting ID override (records with id > startFromId).
     */
    private Long startFromId;

    /**
     * Dry run flag. When true, records are extracted, evaluated, and mapped,
     * but OpenSearch index writes and persistent checkpoint mutations are bypassed.
     */
    @Builder.Default
    private boolean dryRun = false;

    /**
     * Optional execution identifier. Auto-generated as UUID if omitted.
     */
    private String runId;

    /**
     * Optional explicit physical target index or alias override (used during index migrations).
     */
    private String targetIndex;

    public int getEffectiveBatchSize() {
        if (batchSize <= 0) return 100;
        return Math.min(batchSize, 1000);
    }
}

