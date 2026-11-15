package com.hyrrapp.modules.support.architecture.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BoundedContextDto {
    private String contextId;
    private String name;
    private String businessPurpose;
    private List<String> responsibilities;
    private List<String> explicitExclusions;
    private String candidateServiceBoundary;
    private String serviceClassification;
    private List<String> ownedData;
    private List<String> referencedExternalData;
    private List<String> upstreamContexts;
    private List<String> downstreamContexts;
    private List<Integer> relevantRoadmapModules;
}

