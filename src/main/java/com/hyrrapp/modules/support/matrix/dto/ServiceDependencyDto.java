package com.hyrrapp.modules.support.matrix.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceDependencyDto {
    private String dependencyId;
    private String sourceService;
    private String targetService;
    private String businessPurpose;
    private String communicationStyle;
    private String failureImpact;
    private String fallbackBehavior;
    private String status;
}

