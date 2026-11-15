package com.hyrrapp.modules.support.analytics.intelligence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationIntelligenceDto {
    private long totalEscalationEvents;
    private long uniqueEscalatedTickets;
    private long totalEligibleTickets;
    private Double escalationRatePercent;
    private Map<String, Long> escalationsByPriority;
    private Map<String, Long> escalationsByCategory;
    private Map<String, Long> escalationsByType;
    private Map<String, Long> escalationsBySourceQueue;
    private Map<String, Long> escalationsByDestQueue;
    private Double avgTimeToFirstEscalationMinutes;
    private long escalationsWithSlaBreach;
    private long escalationsFollowedByReopen;
    private long sampleSize;
    private String dataCompleteness;
}

