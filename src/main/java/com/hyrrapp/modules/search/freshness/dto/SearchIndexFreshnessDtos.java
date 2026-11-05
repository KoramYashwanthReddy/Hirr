package com.hyrrapp.modules.search.freshness.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Data Transfer Objects for HUSP Module 83: Search Index Freshness and Data Quality Monitoring.
 */
public class SearchIndexFreshnessDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class IndexFreshnessOverviewDto implements Serializable {
        private long totalSourceRecords;
        private long totalIndexedDocuments;
        private long totalStaleDocuments;
        private long totalMissingDocuments;
        private long totalUnexpectedDocuments;
        private long totalDuplicateDocuments;
        private long totalFieldInconsistencies;

        private double avgSyncDelayMs;
        private double p95SyncDelayMs;
        private double maxSyncDelayMs;

        private String syncHealthStatus; // HEALTHY, DEGRADED, CRITICAL
        private LocalDateTime lastVerificationTime;
        private int activeFailuresCount;
        private int reconciledTodayCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SourceToIndexComparisonDto implements Serializable {
        private String documentId;
        private String category; // PEOPLE, JOB, COMPANY, SKILL
        private Long sourceVersion;
        private Long indexedVersion;
        private LocalDateTime sourceUpdatedAt;
        private LocalDateTime indexedAt;
        private long syncDelayMs;
        private String status; // IN_SYNC, STALE, MISSING, UNEXPECTED, FIELD_MISMATCH
        private Map<String, FieldDifferenceDto> fieldDiscrepancies;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class FieldDifferenceDto implements Serializable {
        private String fieldName;
        private Object sourceValue;
        private Object indexedValue;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class IndexDataQualityFindingDto implements Serializable {
        private String findingId;
        private String severity; // CRITICAL, WARNING, INFO
        private String category; // PEOPLE, JOB, COMPANY, SKILL
        private String inconsistencyType; // STALE_DOCUMENT, MISSING_DOCUMENT, UNEXPECTED_DOCUMENT, DUPLICATE_DOCUMENT, FIELD_MISMATCH, INVALID_DOCUMENT, MAPPING_MISMATCH
        private String documentId;
        private String title;
        private String observedIssue;
        private String sourceValue;
        private String indexedValue;
        private String status; // IDENTIFIED, RECONCILING, RECONCILED, IGNORED
        private LocalDateTime detectedAt;
        private LocalDateTime reconciledAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class IndexSyncFailureDto implements Serializable {
        private String failureId;
        private String operation; // INDEX, UPDATE, DELETE, BULK
        private String category;
        private String documentId;
        private String failureReason;
        private String errorType; // OPENSEARCH_TIMEOUT, VERSION_CONFLICT, MAPPING_REJECTION, NETWORK_ERROR
        private int retryCount;
        private int maxRetries;
        private String status; // FAILED, RETRYING, EXHAUSTED, RESOLVED
        private LocalDateTime failedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ReconciliationActionDto implements Serializable {
        private String actionType; // REINDEX_DOCUMENT, REMOVE_OBSOLETE, REBUILD_CATEGORY, REPROCESS_FAILED_EVENT
        private String documentId;
        private String category;
        private String reason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ReconciliationResultDto implements Serializable {
        private String reconciliationId;
        private String actionType;
        private String documentId;
        private String category;
        private String status; // SUCCESS, FAILED
        private String message;
        private LocalDateTime executedAt;
        private boolean verifiedInSync;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class VerificationJobDto implements Serializable {
        private String jobId;
        private String verificationType; // INCREMENTAL, FULL, TARGETED
        private String category;
        private long recordsInspected;
        private int findingsCount;
        private String status; // RUNNING, COMPLETED, FAILED
        private long durationMs;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;
    }
}

