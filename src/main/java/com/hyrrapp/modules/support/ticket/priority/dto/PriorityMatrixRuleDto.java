package com.hyrrapp.modules.support.ticket.priority.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriorityMatrixRuleDto {
    private Long id;
    private String ruleKey;
    private String severityCode;
    private String urgencyCode;
    private String impactCode;
    private String recommendedPriorityCode;
    private String description;
    private boolean isActive;
}

