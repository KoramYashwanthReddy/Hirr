package com.hyrrapp.modules.pipeline.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class EnterprisePipelineDtos {

    private EnterprisePipelineDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PipelineDomainOption {
        private String domainKey;
        private String label;
        private String description;
        private String scope;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PipelineJobOption {
        private Long jobId;
        private String title;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EnterprisePipelineBoardResponse {
        private String domainKey;
        private String domainLabel;
        private String activeRole;
        private Long selectedJobId;
        private String selectedJobTitle;
        private long totalItems;
        @Builder.Default
        private List<PipelineDomainOption> availableDomains = new ArrayList<>();
        @Builder.Default
        private List<PipelineJobOption> availableJobs = new ArrayList<>();
        @Builder.Default
        private List<PipelineColumnDto> columns = new ArrayList<>();
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PipelineColumnDto {
        private String stageKey;
        private String label;
        private int count;
        @Builder.Default
        private List<PipelineCardDto> cards = new ArrayList<>();
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PipelineCardDto {
        private Long id;
        private String referenceCode;
        private String title;
        private String subtitle;
        private String stageKey;
        private String priority;
        private String assignee;
        private String tenantOrOrg;
        private String updatedAt;
        @Builder.Default
        private List<String> allowedNextStages = new ArrayList<>();
        @Builder.Default
        private Map<String, String> metadata = new LinkedHashMap<>();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PipelineTransitionRequest {
        @NotBlank(message = "Pipeline domain is required")
        private String domainKey;
        @NotNull(message = "Item ID is required")
        private Long itemId;
        @NotBlank(message = "Target stage is required")
        private String targetStage;
        private String notes;
    }
}
