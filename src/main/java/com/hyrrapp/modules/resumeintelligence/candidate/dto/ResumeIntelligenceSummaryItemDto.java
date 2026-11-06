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
}

