package com.hyrrapp.modules.resumeintelligence.candidate.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResumeIntelligenceSummaryItemDto {

    private Long id;
    private String filename;
    private Long fileSize;
    private String mimeType;
    private Integer version;
    private Boolean primary;
    private LocalDateTime uploadDate;
    private LocalDateTime lastUpdated;

    private String processingStatus;
    private Long processingJobId;
    private String reviewStatus;
    private Long stagingId;

    private Double qualityScore;
    private String qualityGrade;
    private Double completenessScore;

    private boolean canRetry;
    private String downloadUri;
    private String previewUri;

    @com.fasterxml.jackson.annotation.JsonProperty("documentId")
    public Long getDocumentId() {
        return this.id;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("isPrimary")
    public Boolean getIsPrimary() {
        return this.primary;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("versionNumber")
    public Integer getVersionNumber() {
        return this.version;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("orchestrationStatus")
    public String getOrchestrationStatus() {
        return this.processingStatus;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("fileSizeBytes")
    public Long getFileSizeBytes() {
        return this.fileSize;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("uploadedAt")
    public LocalDateTime getUploadedAt() {
        return this.uploadDate;
    }
}

