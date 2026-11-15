package com.hyrrapp.modules.support.matrix.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceResponsibilityDto {
    private String serviceId;
    private String name;
    private String implementationClassification;
    private String owningContext;
    private String candidateDeploymentUnit;
    private String businessPurpose;
    private List<String> primaryResponsibilities;
    private List<String> explicitExclusions;
    private List<String> ownedEntities;
    private List<String> ownedApis;
    private List<String> publishedEvents;
    private List<String> consumedEvents;
    private String securityResponsibilities;
    private String operationalResponsibilities;
    private List<Integer> relatedRoadmapModules;
    private String implementationStatus;
}

