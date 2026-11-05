package com.hyrrapp.search.template.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.saved.dto.SavedSearchDtos.SavedSearchCriteriaDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SearchTemplateDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "DTO representing a reusable search template")
    public static class SearchTemplateDto implements Serializable {
        private Long id;
        private String templateId;
        private Long userId;
        private Long tenantId;
        private String name;
        private String description;
        private String category;
        private List<String> tags;
        private String domain;
        private SavedSearchCriteriaDto criteria;
        private int schemaVersion;
        private int usageCount;
        private LocalDateTime lastUsedAt;
        private Long version;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Request body to create a search template")
    public static class CreateSearchTemplateRequest implements Serializable {
        @NotBlank(message = "Template name is required")
        @Size(max = 255, message = "Template name must not exceed 255 characters")
        private String name;

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        private String description;

        @Builder.Default
        private String category = "GENERAL";

        @Builder.Default
        private List<String> tags = new ArrayList<>();

        @Builder.Default
        private String domain = "JOB";

        private SavedSearchCriteriaDto criteria;

        private String sourceHistoryExecutionId;
        private String sourceSavedSearchId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Request body to update a search template")
    public static class UpdateSearchTemplateRequest implements Serializable {
        @Size(max = 255, message = "Template name must not exceed 255 characters")
        private String name;

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        private String description;

        private String category;
        private List<String> tags;
        private String domain;
        private SavedSearchCriteriaDto criteria;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class TemplateExecutionResultDto implements Serializable {
        private String templateId;
        private String templateName;
        private String domain;
        private int totalMatches;
        private int page;
        private int size;
        private List<?> results;
        private String executionId;
        private LocalDateTime executedAt;
        private boolean personalized;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateSavedSearchFromTemplateRequest implements Serializable {
        private String name;
        private String description;
        @Builder.Default
        private Boolean alertEnabled = true;
        @Builder.Default
        private String alertFrequency = "DAILY";
        @Builder.Default
        private String notificationChannel = "IN_APP_AND_EMAIL";
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TemplateValidationResultDto implements Serializable {
        private boolean valid;
        private int schemaVersion;
        private boolean backwardCompatible;
        @Builder.Default
        private List<String> warnings = new ArrayList<>();
        @Builder.Default
        private List<String> errors = new ArrayList<>();
    }
}

