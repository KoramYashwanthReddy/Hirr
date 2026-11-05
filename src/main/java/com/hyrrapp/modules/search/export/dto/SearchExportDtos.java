package com.hyrrapp.modules.search.export.dto;

import com.hyrrapp.modules.search.export.enums.ExportAuditAction;
import com.hyrrapp.modules.search.export.enums.ExportFileFormat;
import com.hyrrapp.modules.search.export.enums.ExportJobStatus;
import com.hyrrapp.modules.search.export.enums.ExportScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class SearchExportDtos {

    private SearchExportDtos() {}

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateExportJobRequest {
        @NotBlank(message = "Export name is required")
        @Size(max = 255, message = "Export name must not exceed 255 characters")
        private String exportName;

        @NotNull(message = "File format is required")
        private ExportFileFormat fileFormat;

        @NotNull(message = "Export scope is required")
        private ExportScope exportScope;

        private String domain;
        private String searchQuery;
        private Map<String, String> filters;
        private List<String> selectedRecordIds;
        private List<String> selectedColumns;
        private String reportTitle;
        private String description;
        private String savedSearchId;
        private String templateId;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ExportJobResponse {
        private String jobId;
        private String exportName;
        private ExportFileFormat fileFormat;
        private ExportScope exportScope;
        private ExportJobStatus status;
        private Integer totalRecords;
        private Integer processedRecords;
        private Integer progressPercent;
        private String errorCategory;
        private String errorMessage;
        private String reportId;
        private LocalDateTime createdAt;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;
        private LocalDateTime expiresAt;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SearchReportResponse {
        private String reportId;
        private String jobId;
        private String reportName;
        private String description;
        private ExportFileFormat fileFormat;
        private Long fileSizeBytes;
        private String fileSha256;
        private Integer recordCount;
        private Integer downloadCount;
        private LocalDateTime lastDownloadedAt;
        private LocalDateTime createdAt;
        private LocalDateTime expiresAt;
        private boolean expired;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ExportPreviewResponse {
        private Integer estimatedRecordCount;
        private List<ExportFieldDefinitionDto> availableColumns;
        private List<Map<String, Object>> sampleRows;
        private ExportFileFormat fileFormat;
        private ExportScope exportScope;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ExportFieldDefinitionDto {
        private String fieldKey;
        private String label;
        private boolean sensitive;
        private boolean authorized;
        private String category;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ExportAuditRecordResponse {
        private String auditId;
        private ExportAuditAction actionType;
        private String jobId;
        private String reportId;
        private String details;
        private String metadataJson;
        private LocalDateTime createdAt;
    }
}

