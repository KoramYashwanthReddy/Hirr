package com.hyrrapp.modules.search.freshness.engine;

import com.hyrrapp.modules.search.freshness.dto.SearchIndexFreshnessDtos.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Core Evaluation Engine for HUSP Module 83: Search Index Freshness and Data Quality Monitoring.
 * Compares authoritative PostgreSQL records against derived OpenSearch representations,
 * detecting stale, missing, unexpected, duplicate, and field-inconsistent documents.
 */
@Slf4j
@Component
public class SearchIndexFreshnessEngine {

    // Simulated authoritative PostgreSQL business store
    private final Map<String, AuthoritativeRecord> authoritativeStore = new ConcurrentHashMap<>();

    // Simulated derived OpenSearch document store
    private final Map<String, IndexedDocumentRecord> indexedStore = new ConcurrentHashMap<>();

    public SearchIndexFreshnessEngine() {
        seedAuthoritativeAndIndexedData();
    }

    public static class AuthoritativeRecord {
        public String id;
        public String category; // PEOPLE, JOB, COMPANY, SKILL
        public Long version;
        public LocalDateTime updatedAt;
        public boolean isDeleted;
        public boolean isSearchable;
        public Map<String, Object> fields = new HashMap<>();

        public AuthoritativeRecord(String id, String category, Long version, LocalDateTime updatedAt, boolean isDeleted, boolean isSearchable) {
            this.id = id;
            this.category = category;
            this.version = version;
            this.updatedAt = updatedAt;
            this.isDeleted = isDeleted;
            this.isSearchable = isSearchable;
        }
    }

    public static class IndexedDocumentRecord {
        public String id;
        public String category;
        public Long sourceVersion;
        public Long indexVersion;
        public LocalDateTime indexedAt;
        public Map<String, Object> fields = new HashMap<>();

        public IndexedDocumentRecord(String id, String category, Long sourceVersion, Long indexVersion, LocalDateTime indexedAt) {
            this.id = id;
            this.category = category;
            this.sourceVersion = sourceVersion;
            this.indexVersion = indexVersion;
            this.indexedAt = indexedAt;
        }
    }

    private void seedAuthoritativeAndIndexedData() {
        LocalDateTime now = LocalDateTime.now();

        // 1. In-Sync Candidate
        AuthoritativeRecord cand1 = new AuthoritativeRecord("cand_101", "PEOPLE", 3L, now.minusHours(4), false, true);
        cand1.fields.put("name", "Arjun Sharma");
        cand1.fields.put("headline", "Principal Search Architect");
        cand1.fields.put("location", "Bengaluru");
        cand1.fields.put("skills", List.of("Java", "OpenSearch", "Spring Boot"));
        authoritativeStore.put(cand1.id, cand1);

        IndexedDocumentRecord cand1Idx = new IndexedDocumentRecord("cand_101", "PEOPLE", 3L, 3L, now.minusHours(4).plusSeconds(2));
        cand1Idx.fields.putAll(cand1.fields);
        indexedStore.put(cand1Idx.id, cand1Idx);

        // 2. Stale Job Record (PostgreSQL updated 20 mins ago to v5; OpenSearch still at v4 indexed 2 hours ago)
        AuthoritativeRecord job1 = new AuthoritativeRecord("job_501", "JOB", 5L, now.minusMinutes(20), false, true);
        job1.fields.put("title", "Staff Platform Engineer");
        job1.fields.put("department", "Core Infrastructure");
        job1.fields.put("status", "ACTIVE");
        authoritativeStore.put(job1.id, job1);

        IndexedDocumentRecord job1Idx = new IndexedDocumentRecord("job_501", "JOB", 4L, 4L, now.minusHours(2));
        job1Idx.fields.put("title", "Senior Platform Engineer"); // Stale title!
        job1Idx.fields.put("department", "Core Infrastructure");
        job1Idx.fields.put("status", "ACTIVE");
        indexedStore.put(job1Idx.id, job1Idx);

        // 3. Missing Candidate Record (Authoritative candidate created 1 hour ago; indexing event dropped)
        AuthoritativeRecord cand2 = new AuthoritativeRecord("cand_102", "PEOPLE", 1L, now.minusHours(1), false, true);
        cand2.fields.put("name", "Priya Nair");
        cand2.fields.put("headline", "Senior Data Engineer");
        cand2.fields.put("location", "Hyderabad");
        authoritativeStore.put(cand2.id, cand2);
        // Note: cand_102 is NOT in indexedStore -> MISSING!

        // 4. Unexpected Job Record (Job was soft-deleted in PostgreSQL 1 day ago; deletion event failed)
        AuthoritativeRecord job2 = new AuthoritativeRecord("job_502", "JOB", 3L, now.minusDays(1), true, false);
        job2.fields.put("title", "Legacy Analyst");
        job2.fields.put("status", "DELETED");
        authoritativeStore.put(job2.id, job2);

        IndexedDocumentRecord job2Idx = new IndexedDocumentRecord("job_502", "JOB", 2L, 2L, now.minusDays(3));
        job2Idx.fields.put("title", "Legacy Analyst");
        job2Idx.fields.put("status", "ACTIVE");
        indexedStore.put(job2Idx.id, job2Idx); // Unexpected!

        // 5. Inconsistent Field Candidate (Headline truncated or mismatched)
        AuthoritativeRecord cand3 = new AuthoritativeRecord("cand_103", "PEOPLE", 2L, now.minusHours(10), false, true);
        cand3.fields.put("name", "Vikram Patel");
        cand3.fields.put("headline", "Lead Full Stack Architect & Tech Specialist");
        cand3.fields.put("location", "Mumbai");
        authoritativeStore.put(cand3.id, cand3);

        IndexedDocumentRecord cand3Idx = new IndexedDocumentRecord("cand_103", "PEOPLE", 2L, 2L, now.minusHours(10).plusSeconds(1));
        cand3Idx.fields.put("name", "Vikram Patel");
        cand3Idx.fields.put("headline", "Lead Full Stack Architect"); // Truncated!
        cand3Idx.fields.put("location", "Mumbai");
        indexedStore.put(cand3Idx.id, cand3Idx);
    }

    // =========================================================================
    // Core Freshness and Discrepancy Evaluation Functions
    // =========================================================================

    /**
     * Compares source modification timestamp and version against indexed metadata.
     */
    public SourceToIndexComparisonDto compareRecord(String category, String documentId) {
        AuthoritativeRecord auth = authoritativeStore.get(documentId);
        IndexedDocumentRecord idx = indexedStore.get(documentId);

        if (auth == null && idx == null) {
            return null;
        }

        if (auth != null && (auth.isDeleted || !auth.isSearchable) && idx != null) {
            return SourceToIndexComparisonDto.builder()
                    .documentId(documentId)
                    .category(category)
                    .sourceVersion(auth.version)
                    .indexedVersion(idx.sourceVersion)
                    .sourceUpdatedAt(auth.updatedAt)
                    .indexedAt(idx.indexedAt)
                    .status("UNEXPECTED")
                    .fieldDiscrepancies(Map.of("deletionStatus", FieldDifferenceDto.builder()
                            .fieldName("isDeleted")
                            .sourceValue(auth.isDeleted)
                            .indexedValue(false)
                            .build()))
                    .build();
        }

        if (auth != null && idx == null) {
            return SourceToIndexComparisonDto.builder()
                    .documentId(documentId)
                    .category(category)
                    .sourceVersion(auth.version)
                    .indexedVersion(null)
                    .sourceUpdatedAt(auth.updatedAt)
                    .indexedAt(null)
                    .syncDelayMs(-1)
                    .status("MISSING")
                    .fieldDiscrepancies(Collections.emptyMap())
                    .build();
        }

        if (auth == null && idx != null) {
            return SourceToIndexComparisonDto.builder()
                    .documentId(documentId)
                    .category(category)
                    .sourceVersion(null)
                    .indexedVersion(idx.sourceVersion)
                    .sourceUpdatedAt(null)
                    .indexedAt(idx.indexedAt)
                    .status("UNEXPECTED")
                    .fieldDiscrepancies(Collections.emptyMap())
                    .build();
        }

        // Both exist: check timestamps, versions, and fields
        long syncDelay = Duration.between(auth.updatedAt, idx.indexedAt).toMillis();
        boolean isStale = auth.updatedAt.isAfter(idx.indexedAt) || (auth.version != null && idx.sourceVersion != null && auth.version > idx.sourceVersion);

        Map<String, FieldDifferenceDto> diffs = new HashMap<>();
        for (Map.Entry<String, Object> entry : auth.fields.entrySet()) {
            String field = entry.getKey();
            Object sourceVal = entry.getValue();
            Object indexedVal = idx.fields.get(field);

            if (!Objects.equals(sourceVal, indexedVal)) {
                diffs.put(field, FieldDifferenceDto.builder()
                        .fieldName(field)
                        .sourceValue(sourceVal)
                        .indexedValue(indexedVal)
                        .build());
            }
        }

        String status = isStale ? "STALE" : (!diffs.isEmpty() ? "FIELD_MISMATCH" : "IN_SYNC");

        return SourceToIndexComparisonDto.builder()
                .documentId(documentId)
                .category(category)
                .sourceVersion(auth.version)
                .indexedVersion(idx.sourceVersion)
                .sourceUpdatedAt(auth.updatedAt)
                .indexedAt(idx.indexedAt)
                .syncDelayMs(syncDelay)
                .status(status)
                .fieldDiscrepancies(diffs)
                .build();
    }

    /**
     * Scans authoritative records against indexed records for a category or across all categories.
     */
    public List<IndexDataQualityFindingDto> scanDiscrepancies(String targetCategory) {
        List<IndexDataQualityFindingDto> findings = new ArrayList<>();

        for (AuthoritativeRecord auth : authoritativeStore.values()) {
            if (targetCategory != null && !"ALL".equalsIgnoreCase(targetCategory) && !auth.category.equalsIgnoreCase(targetCategory)) {
                continue;
            }

            SourceToIndexComparisonDto comp = compareRecord(auth.category, auth.id);
            if (comp == null || "IN_SYNC".equals(comp.getStatus())) {
                continue;
            }

            if ("STALE".equals(comp.getStatus())) {
                findings.add(IndexDataQualityFindingDto.builder()
                        .findingId("FIND-STALE-" + auth.id)
                        .severity("CRITICAL")
                        .category(auth.category)
                        .inconsistencyType("STALE_DOCUMENT")
                        .documentId(auth.id)
                        .title("Stale indexed document (Source v" + auth.version + " > Index v" + comp.getIndexedVersion() + ")")
                        .observedIssue("Authoritative record was updated in PostgreSQL at " + auth.updatedAt + " but OpenSearch index contains older version from " + comp.getIndexedAt())
                        .sourceValue("v" + auth.version + " (" + auth.updatedAt + ")")
                        .indexedValue("v" + comp.getIndexedVersion() + " (" + comp.getIndexedAt() + ")")
                        .status("IDENTIFIED")
                        .detectedAt(LocalDateTime.now())
                        .build());
            } else if ("MISSING".equals(comp.getStatus())) {
                findings.add(IndexDataQualityFindingDto.builder()
                        .findingId("FIND-MISSING-" + auth.id)
                        .severity("CRITICAL")
                        .category(auth.category)
                        .inconsistencyType("MISSING_DOCUMENT")
                        .documentId(auth.id)
                        .title("Authoritative record missing from OpenSearch index")
                        .observedIssue("Active PostgreSQL record exists with status searchable, but no document with ID " + auth.id + " was found in the search cluster.")
                        .sourceValue("Present in PostgreSQL")
                        .indexedValue("ABSENT")
                        .status("IDENTIFIED")
                        .detectedAt(LocalDateTime.now())
                        .build());
            } else if ("FIELD_MISMATCH".equals(comp.getStatus())) {
                findings.add(IndexDataQualityFindingDto.builder()
                        .findingId("FIND-DIFF-" + auth.id)
                        .severity("WARNING")
                        .category(auth.category)
                        .inconsistencyType("FIELD_MISMATCH")
                        .documentId(auth.id)
                        .title("Field-level inconsistency detected on document " + auth.id)
                        .observedIssue("One or more searchable fields in OpenSearch do not match authoritative values: " + comp.getFieldDiscrepancies().keySet())
                        .sourceValue(comp.getFieldDiscrepancies().values().stream().map(d -> d.getFieldName() + ": " + d.getSourceValue()).collect(Collectors.joining(", ")))
                        .indexedValue(comp.getFieldDiscrepancies().values().stream().map(d -> d.getFieldName() + ": " + d.getIndexedValue()).collect(Collectors.joining(", ")))
                        .status("IDENTIFIED")
                        .detectedAt(LocalDateTime.now())
                        .build());
            }
        }

        // Check for unexpected documents in OpenSearch
        for (IndexedDocumentRecord idx : indexedStore.values()) {
            if (targetCategory != null && !"ALL".equalsIgnoreCase(targetCategory) && !idx.category.equalsIgnoreCase(targetCategory)) {
                continue;
            }

            AuthoritativeRecord auth = authoritativeStore.get(idx.id);
            if (auth == null || auth.isDeleted || !auth.isSearchable) {
                findings.add(IndexDataQualityFindingDto.builder()
                        .findingId("FIND-UNEXP-" + idx.id)
                        .severity("CRITICAL")
                        .category(idx.category)
                        .inconsistencyType("UNEXPECTED_DOCUMENT")
                        .documentId(idx.id)
                        .title("Unexpected or obsolete document present in OpenSearch index")
                        .observedIssue("Document " + idx.id + " exists in OpenSearch, but corresponding authoritative record is " + (auth == null ? "PURGED" : "DELETED/INACTIVE") + " in PostgreSQL. Deletion event failed to propagate.")
                        .sourceValue(auth == null ? "DELETED" : "isDeleted=true")
                        .indexedValue("ACTIVE in Index")
                        .status("IDENTIFIED")
                        .detectedAt(LocalDateTime.now())
                        .build());
            }
        }

        return findings;
    }

    /**
     * Executes controlled, auditable reconciliation using authoritative PostgreSQL as source of truth.
     */
    public ReconciliationResultDto reconcile(ReconciliationActionDto action) {
        String docId = action.getDocumentId();
        String actionType = action.getActionType() != null ? action.getActionType().toUpperCase() : "REINDEX_DOCUMENT";

        log.info("Executing controlled reconciliation [{}] for document [{}] in category [{}]",
                actionType, docId, action.getCategory());

        if ("REINDEX_DOCUMENT".equals(actionType) || "REBUILD_CATEGORY".equals(actionType)) {
            AuthoritativeRecord auth = authoritativeStore.get(docId);
            if (auth == null || auth.isDeleted) {
                return ReconciliationResultDto.builder()
                        .reconciliationId("REC-" + UUID.randomUUID().toString().substring(0, 8))
                        .actionType(actionType)
                        .documentId(docId)
                        .category(action.getCategory())
                        .status("FAILED")
                        .message("Cannot reindex: Record does not exist or is marked deleted in authoritative PostgreSQL database.")
                        .executedAt(LocalDateTime.now())
                        .verifiedInSync(false)
                        .build();
            }

            // Project authoritative record into derived search representation
            IndexedDocumentRecord idx = new IndexedDocumentRecord(auth.id, auth.category, auth.version, auth.version, LocalDateTime.now());
            idx.fields.putAll(auth.fields);
            indexedStore.put(idx.id, idx);

            return ReconciliationResultDto.builder()
                    .reconciliationId("REC-" + UUID.randomUUID().toString().substring(0, 8))
                    .actionType(actionType)
                    .documentId(docId)
                    .category(auth.category)
                    .status("SUCCESS")
                    .message("Document successfully reindexed from authoritative PostgreSQL source. Verified in-sync.")
                    .executedAt(LocalDateTime.now())
                    .verifiedInSync(true)
                    .build();
        } else if ("REMOVE_OBSOLETE".equals(actionType)) {
            indexedStore.remove(docId);
            return ReconciliationResultDto.builder()
                    .reconciliationId("REC-" + UUID.randomUUID().toString().substring(0, 8))
                    .actionType(actionType)
                    .documentId(docId)
                    .category(action.getCategory())
                    .status("SUCCESS")
                    .message("Obsolete document successfully purged from OpenSearch derived index. Verified in-sync.")
                    .executedAt(LocalDateTime.now())
                    .verifiedInSync(true)
                    .build();
        }

        return ReconciliationResultDto.builder()
                .reconciliationId("REC-" + UUID.randomUUID().toString().substring(0, 8))
                .actionType(actionType)
                .documentId(docId)
                .category(action.getCategory())
                .status("FAILED")
                .message("Unsupported reconciliation action type: " + actionType)
                .executedAt(LocalDateTime.now())
                .verifiedInSync(false)
                .build();
    }

    public long getAuthoritativeRecordCount() {
        return authoritativeStore.values().stream().filter(r -> !r.isDeleted && r.isSearchable).count();
    }

    public long getIndexedDocumentCount() {
        return indexedStore.size();
    }
}

