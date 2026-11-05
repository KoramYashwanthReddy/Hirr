# Module 12: Historical Extraction and Keyset Pagination

## 1. Problem Statement: High-Offset vs. Keyset Pagination
When backfilling hundreds of thousands of historical records, traditional `OFFSET / LIMIT` pagination suffers from severe performance degradation ($O(N)$ scanning on large offsets) and data skipping/duplication if rows are inserted or deleted concurrently.

## 2. Keyset (Seek-Based) Pagination Design
HUSP historical extraction employs keyset pagination using the monotonically increasing surrogate primary key `id`:

$$\text{Query: } \text{SELECT } * \text{ FROM table WHERE id } > \text{lastProcessedId ORDER BY id ASC LIMIT } :batchSize$$

### Advantages:
1. **$O(\log N)$ Index Seek**: PostgreSQL performs an index seek on the primary key index (`PK_...`) regardless of whether processing row 1 or row 1,000,000.
2. **Stable Pagination Window**: New records inserted ahead of or behind the cursor do not cause offset shifting or skipped records.
3. **Bounded Memory Footprint**: At any given moment, the JVM only holds `batchSize` records in memory (default 100, max 1,000).

## 3. Extractor Interface Contract
The contract `HistoricalDataExtractor<T>` encapsulates this mechanism:
```java
public interface HistoricalDataExtractor<T> {
    IndexFamily getSupportedFamily();
    List<T> extractBatch(Long lastProcessedId, int batchSize);
    Long extractId(T record);
    boolean isEligible(T record);
    SearchDocumentEnvelope mapToDocument(T record);
}
```

## 4. Keyset Progression Loop
In `SearchBackfillOrchestrator`:
1. Retrieve initial cursor from `request.getStartFromId()` or existing `checkpoint.getLastProcessedId()` (defaulting to 0L).
2. Fetch batch of size $B = \text{request.getEffectiveBatchSize()}$.
3. If batch is empty or size $< B$, mark EOF.
4. Update cursor to `max(record.getId())` across the extracted batch.
5. Persist progress to `BackfillCheckpoint` atomically.

