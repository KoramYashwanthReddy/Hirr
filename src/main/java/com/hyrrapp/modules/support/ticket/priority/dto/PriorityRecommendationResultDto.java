package com.hyrrapp.modules.support.ticket.priority.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriorityRecommendationResultDto {
    private String recommendedPriority;
    private String severityCode;
    private String urgencyCode;
    private String impactCode;
    private String matchedRuleKey;
    private String explanation;
}

