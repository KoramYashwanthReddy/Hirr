# Module 12: OpenSearch Batch Indexing

## 1. Overview
The `HistoricalBatchIndexer` component manages the submission of mapped canonical search documents to OpenSearch using the official OpenSearch Java 2.x Client.

## 2. Bulk Request Architecture
Batch indexing uses OpenSearch's high-throughput `_bulk` API. Rather than writing to physical versioned indices directly, backfill targets the managed write alias defined in Module 11 (`hirrapp_candidates_write`, `hirrapp_jobs_write`, `hirrapp_companies_write`, `hirrapp_documents_write`):

```java
BulkRequest.Builder bulkBuilder = new BulkRequest.Builder();
for (SearchDocumentEnvelope doc : envelopes) {
    bulkBuilder.operations(op -> op
        .index(idx -> idx
            .index(family.getWriteAlias())
            .id(doc.getId())
            .document(doc)
        )
    );
}
BulkResponse response = client.bulk(bulkBuilder.build());
```

## 3. Response Inspection and Partial Failure Handling
OpenSearch `BulkResponse` returns HTTP 200 even if individual operations fail. `HistoricalBatchIndexer` explicitly inspects `response.errors()`:
* If `response.errors() == false`: All operations succeeded. Return `indexedCount = envelopes.size()`.
* If `response.errors() == true`: Iterate over `response.items()`.
  - For items where `item.error() != null`, extract `item.id()`, `item.error().reason()`, `item.error().type()`, and HTTP `item.status()`.
  - Increment `failedCount` and log warnings with the specific document ID and reason.
  - Successfully indexed items in the same batch are preserved and counted in `indexedCount`.

## 4. Dry-Run and Local Simulation Mode
* **`dryRun == true`**: `HistoricalBatchIndexer` logs the simulation and returns success metrics without making any network calls or mutating indices.
* **OpenSearch Disabled / Unconfigured**: When running in lightweight test environments or local development where `hyrrapp.search.opensearch.enabled=false`, the indexer logs informational simulation messages and completes gracefully without throwing `NullPointerException`.

