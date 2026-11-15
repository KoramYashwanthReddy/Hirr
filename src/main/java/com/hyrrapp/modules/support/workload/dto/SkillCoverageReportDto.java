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
public class SkillCoverageReportDto {
    private String skillCode;
    private String skillName;
    private int totalVerifiedAgents;
    private int availableAgents;
    private int totalCapacity;
    private int activeWorkload;
    private double coverageRatio;
    private List<String> coveredQueues;
    private boolean shortageDetected;
}

