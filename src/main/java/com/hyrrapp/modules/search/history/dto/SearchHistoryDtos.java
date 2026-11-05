package com.hyrrapp.modules.search.history.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.SavedSearchCriteriaDto;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

public class SearchHistoryDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchExecutionHistoryDto implements Serializable {
        private Long id;
        private String executionId;
        private Long userId;
        private Long tenantId;
        private String domain;
        private String title;
        private String queryText;
        private SavedSearchCriteriaDto criteria;
        private String filtersSummary;
        private String sortCriteria;
        private String status;
        private int resultCount;
        private long durationMs;
        private String source;
        private int schemaVersion;
        private LocalDateTime executedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecordSearchExecutionRequest implements Serializable {
        @Builder.Default
        private String domain = "JOB";

        @Size(max = 255)
        private String title;

        @Size(max = 500)
        private String queryText;

        private SavedSearchCriteriaDto criteria;

        @Size(max = 1000)
        private String filtersSummary;

        private String sortCriteria;

        @Builder.Default
        private String status = "SUCCESS";

        @Builder.Default
        private Integer resultCount = 0;

        @Builder.Default
        private Long durationMs = 0L;

        @Builder.Default
        private String source = "DIRECT_SEARCH";
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ReExecuteHistoryResponse implements Serializable {
        private SearchExecutionHistoryDto historyEntry;
        private String executionId;
        private int totalMatches;
        private List<?> results;
        private LocalDateTime executedAt;
        private boolean personalized;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HistoryRetentionPolicyDto implements Serializable {
        private int maxEntriesPerUser;
        private int retentionDays;
        private long totalPrunedRecords;
    }
}

