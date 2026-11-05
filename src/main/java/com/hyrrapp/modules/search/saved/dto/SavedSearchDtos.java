package com.hyrrapp.modules.search.saved.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SavedSearchDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SavedSearchCriteriaDto implements Serializable {
        private String query;
        private String domain;
        private String location;
        private String company;
        private String experience;
        private String workMode;
        private String employmentType;
        private List<String> skills;
        private Map<String, Object> dynamicFilters;
        private String sort;
        private Integer page;
        private Integer size;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SavedSearchDto implements Serializable {
        private Long id;
        private String searchId;
        private String name;
        private String description;
        private String domain;
        private Long ownerUserId;
        private Long tenantId;
        private String queryText;
        private SavedSearchCriteriaDto criteria;
        private Integer schemaVersion;
        private boolean alertEnabled;
        private String alertFrequency;
        private String notificationChannel;
        private String status;
        private LocalDateTime lastExecutedAt;
        private LocalDateTime lastNotifiedAt;
        private LocalDateTime nextExecutionAt;
        private int lastResultCount;
        private int lastNewResultCount;
        private int executionCount;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateSavedSearchRequest implements Serializable {
        @NotBlank(message = "Search name is required")
        @Size(max = 255, message = "Search name must not exceed 255 characters")
        private String name;

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        private String description;

        @Builder.Default
        private String domain = "JOB";

        private String queryText;
        private SavedSearchCriteriaDto criteria;

        @Builder.Default
        private Boolean alertEnabled = false;

        @Builder.Default
        private String alertFrequency = "DAILY"; // EVERY_15_MINUTES, HOURLY, DAILY, WEEKLY

        @Builder.Default
        private String notificationChannel = "IN_APP_AND_EMAIL";
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateSavedSearchRequest implements Serializable {
        @Size(max = 255, message = "Search name must not exceed 255 characters")
        private String name;

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        private String description;

        private SavedSearchCriteriaDto criteria;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateSearchAlertRequest implements Serializable {
        private Boolean alertEnabled;
        private String alertFrequency; // EVERY_15_MINUTES, HOURLY, DAILY, WEEKLY
        private String notificationChannel; // IN_APP_AND_EMAIL, IN_APP_ONLY, EMAIL_ONLY
        private String status; // ACTIVE, PAUSED, DISABLED
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SavedSearchExecutionResultDto implements Serializable {
        private String searchId;
        private String name;
        private String domain;
        private String executedQuery;
        private int totalMatches;
        private int page;
        private int size;
        private List<?> results;
        private LocalDateTime executedAt;
        private boolean personalized;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AlertEvaluationResultDto implements Serializable {
        private String searchId;
        private String executionId;
        private int totalMatches;
        private int newlyDetectedMatches;
        private boolean notificationDispatched;
        private String notificationChannel;
        private String status;
        private String message;
        private LocalDateTime nextExecutionAt;
        private List<String> newlyMatchedResultIds;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AlertExecutionHistoryDto implements Serializable {
        private Long id;
        private String executionId;
        private String searchId;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;
        private String status;
        private int totalMatches;
        private int newMatchesCount;
        private String notificationStatus;
        private String failureReason;
    }
}

