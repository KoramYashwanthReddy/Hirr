package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityCriterionDto {
    private String criterionId;
    private String formId;
    private String title;
    private String description;
    private String category;
    private Boolean requiredFlag;
    private Double maxPoints;
    private String responseType;
    private Boolean criticalFailure;
    private Integer displayOrder;
    private String optionsJson;
    private LocalDateTime createdAt;
}

