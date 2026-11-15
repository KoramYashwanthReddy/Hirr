package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImpactDimensionResponse {

    private Long id;
    private Long assessmentId;
    private String dimensionType;
    private String scopeName;
    private String impactLevel;
    private String description;
    private String severityImpact;
    private LocalDateTime createdAt;
}

