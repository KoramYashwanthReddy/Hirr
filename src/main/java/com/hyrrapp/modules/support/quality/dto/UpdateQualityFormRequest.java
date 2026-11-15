package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateQualityFormRequest {

    private String name;

    private String description;

    private String applicableCategory;

    private String reviewType;

    private String status; // DRAFT, RETIRED

    private Double passThreshold;

    private List<CreateCriterionRequest> criteria;
}

