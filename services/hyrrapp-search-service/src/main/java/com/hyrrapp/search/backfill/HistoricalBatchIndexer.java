package com.hyrrapp.search.backfill;

import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.BulkRequest;
import org.opensearch.client.opensearch.core.BulkResponse;
import org.opensearch.client.opensearch.core.bulk.BulkResponseItem;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Executes bounded bulk indexing operations against OpenSearch for historical backfill batches.
 * Handles item-level failure inspections, dry-run simulations, and fallback when OpenSearch is unconfigured.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HistoricalBatchIndexer {

    private final OpenSearchProperties properties;
    private final ObjectProvider<OpenSearchClient> clientProvider;
    private final CanonicalIndexRegistry indexRegistry;

    /**
     * Indexes a batch of canonical search document envelopes to the designated index family write alias.
     *
     * @param family    target index family
     * @param envelopes batch of validated search documents
     * @param dryRun    if true, simulated without sending remote requests
     * @return BatchIndexResult with detailed success/failure metrics
     */
    public BatchIndexResult indexBatch(IndexFamily family, List<SearchDocumentEnvelope> envelopes, boolean dryRun) {
        return indexBatch(family, family.getWriteAlias(), envelopes, dryRun);
    }

    /**
     * Indexes a batch of canonical search document envelopes to an explicit target index or alias.
     *
     * @param family              target index family
     * @param targetIndexOrAlias  target physical index or alias name
     * @param envelopes           batch of validated search documents
     * @param dryRun              if true, simulated without sending remote requests
     * @return BatchIndexResult with detailed success/failure metrics
     */
    public BatchIndexResult indexBatch(IndexFamily family, String targetIndexOrAlias, List<SearchDocumentEnvelope> envelopes, boolean dryRun) {
        if (envelopes == null || envelopes.isEmpty()) {
            return BatchIndexResult.builder()
                    .requestedCount(0)
                    .indexedCount(0)
                    .failedCount(0)
                    .errorMessages(Collections.emptyList())
                    .build();
        }

        int count = envelopes.size();
        String targetIndex = (targetIndexOrAlias != null && !targetIndexOrAlias.isBlank())
                ? targetIndexOrAlias.trim()
                : family.getWriteAlias();

        if (dryRun) {
            log.info("[DRY-RUN] Simulating bulk index of {} documents for domain {} to target {}", count, family, targetIndex);
            return BatchIndexResult.builder()
                    .requestedCount(count)
                    .indexedCount(count)
                    .failedCount(0)
                    .errorMessages(Collections.emptyList())
                    .build();
        }

        OpenSearchClient client = clientProvider.getIfAvailable();

        if (!properties.isEnabled() || client == null) {
            log.info("OpenSearch cluster is not enabled/connected. Operating in local simulation mode for {} {} documents to target {}",
                    count, family, targetIndex);
            return BatchIndexResult.builder()
                    .requestedCount(count)
                    .indexedCount(count)
                    .failedCount(0)
                    .errorMessages(Collections.emptyList())
                    .build();
        }

        try {
            BulkRequest.Builder bulkBuilder = new BulkRequest.Builder();
            for (SearchDocumentEnvelope doc : envelopes) {
                bulkBuilder.operations(op -> op
                        .index(idx -> idx
                                .index(targetIndex)
                                .id(doc.getId())
                                .document(doc)
                        )
                );
            }

            BulkResponse response = client.bulk(bulkBuilder.build());

            if (!response.errors()) {
                log.debug("Successfully bulk-indexed {} documents to {}", count, targetIndex);
                return BatchIndexResult.builder()
                        .requestedCount(count)
                        .indexedCount(count)
                        .failedCount(0)
                        .errorMessages(Collections.emptyList())
                        .build();
            }

            int success = 0;
            int failed = 0;
            List<String> errors = new ArrayList<>();

            for (BulkResponseItem item : response.items()) {
                if (item.error() != null) {
                    failed++;
                    String err = String.format("Doc ID %s index failure: %s (type: %s, status: %d)",
                            item.id(),
                            item.error().reason(),
                            item.error().type(),
                            item.status());
                    errors.add(err);
                    log.warn("Bulk indexing partial failure: {}", err);
                } else {
                    success++;
                }
            }

            return BatchIndexResult.builder()
                    .requestedCount(count)
                    .indexedCount(success)
                    .failedCount(failed)
                    .errorMessages(errors)
                    .build();

        } catch (IOException | RuntimeException e) {
            String msg = String.format("Failed to execute bulk index request against %s: %s", targetIndex, e.getMessage());
            log.error(msg, e);
            List<String> errors = new ArrayList<>();
            errors.add(msg);
            return BatchIndexResult.builder()
                    .requestedCount(count)
                    .indexedCount(0)
                    .failedCount(count)
                    .errorMessages(errors)
                    .build();
        }
    }
}

