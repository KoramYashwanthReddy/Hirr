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
public class ArchitectureDecisionRecordDto {
    private String adrId;
    private String title;
    private String status;
    private String owner;
    private String category;
    private String problemStatement;
    private String decisionRationale;
    private List<String> alternativesConsidered;
    private String consequences;
    private List<Integer> relatedRoadmapModules;
}

