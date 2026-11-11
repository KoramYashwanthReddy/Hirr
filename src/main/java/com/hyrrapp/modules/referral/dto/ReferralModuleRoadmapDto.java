package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralModuleReadinessStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralModuleRoadmapDto {
    private int moduleNumber;
    private String moduleCode;
    private String moduleName;
    private String domain;
    private int phase;
    private ReferralModuleReadinessStatus readinessStatus;
    private List<String> dependencies;
    private String integrationTarget;
    private String description;
}

