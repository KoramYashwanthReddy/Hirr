package com.hyrrapp.modules.support.workload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoutingCandidateEvaluationDto {
    private Long agentUserId;
    private String agentName;
    private String agentEmail;
    private String teamName;
    private String departmentName;
    private boolean eligible;
    private int currentWorkload;
    private int maxCapacity;
    private int remainingCapacity;
    private double utilizationPercentage;
    private double overallScore;
    private List<String> matchedSkills;
    private List<String> missingSkills;
    private String rationale;
    private String ineligibilityReason;
}

