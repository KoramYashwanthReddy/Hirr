package com.hyrrapp.modules.support.knowledge.quality.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityFindingDto {
    private String findingId;
    private String auditId;
    private String articleId;
    private int revisionNumber;
    private String findingCategory;
    private String severity;
    private String description;
    private String evidenceReference;
    private String recommendedAction;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
}

