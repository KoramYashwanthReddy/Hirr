package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerSuccessDashboardDto {
    private long totalRelationships;
    private long activeCount;
    private long atRiskCount;
    private long dormantCount;
    private long offboardedCount;
    private long healthyCount;
    private long needsAttentionCount;
    private long unassignedCount;
    private long overdueFollowUpsCount;
    private long openRisksCount;
    private long criticalRisksCount;
    private Map<String, Long> relationshipsBySegment;
    private Map<String, Long> relationshipsByPriority;
    private List<CompanyRelationshipDto> recentlyUpdated;
    private List<CustomerFollowUpActivityDto> urgentFollowUps;
}

