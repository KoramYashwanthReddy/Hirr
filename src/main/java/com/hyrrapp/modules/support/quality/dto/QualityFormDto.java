package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityFormDto {
    private String formId;
    private String name;
    private String description;
    private String applicableCategory;
    private String reviewType;
    private String status;
    private Integer currentVersion;
    private String scoringModel;
    private Double passThreshold;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<QualityCriterionDto> criteria;
}

