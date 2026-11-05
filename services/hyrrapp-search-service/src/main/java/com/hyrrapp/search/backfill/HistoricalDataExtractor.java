package com.hyrrapp.search.backfill;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.index.multitenant.IndexFamily;

import java.util.List;

/**
 * Domain-specific extractor responsible for keyset-paginated extraction,
 * eligibility evaluation, and canonical document mapping for historical records.
 *
 * @param <T> the source projection type
 */
public interface HistoricalDataExtractor<T> {

    /**
     * Target index family domain.
     */
    IndexFamily getSupportedFamily();

    /**
     * Extracts a bounded batch of records where id > lastProcessedId in ascending order.
     *
     * @param lastProcessedId the highest primary key processed in the previous batch (or 0L)
     * @param batchSize       maximum number of records to retrieve
     * @return bounded list of records
     */
    List<T> extractBatch(Long lastProcessedId, int batchSize);

    /**
     * Extracts the primary identifier from the record for cursor tracking.
     */
    Long extractId(T record);

    /**
     * Determines whether the source record is eligible for search indexing.
     */
    boolean isEligible(T record);

    /**
     * Maps the source record to a canonical, validated search document envelope.
     */
    SearchDocumentEnvelope mapToDocument(T record);
}

