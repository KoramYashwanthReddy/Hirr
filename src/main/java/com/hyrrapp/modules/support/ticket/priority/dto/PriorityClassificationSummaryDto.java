package com.hyrrapp.modules.support.ticket.priority.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriorityClassificationSummaryDto {
    private int totalPriorities;
    private int totalSeverities;
    private int totalUrgencies;
    private int totalImpacts;
    private int totalMatrixRules;
    private List<PriorityMatrixRuleDto> matrixRules;
    private List<String> securityInvariants;
}

