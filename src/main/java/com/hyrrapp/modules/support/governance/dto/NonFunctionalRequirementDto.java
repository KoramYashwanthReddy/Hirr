package com.hyrrapp.modules.support.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NonFunctionalRequirementDto {
    private String nfrId;
    private String title;
    private String qualityAttribute;
    private String priority;
    private String approvalStatus;
    private String targetThreshold;
    private String measurementMethod;
    private String verificationStrategy;
    private String verificationStatus;
    private List<Integer> relatedRoadmapModules;
}

