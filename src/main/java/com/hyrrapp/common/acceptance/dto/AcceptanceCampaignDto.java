package com.hyrrapp.common.acceptance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcceptanceCampaignDto {
    private String campaignId;
    private String campaignName;
    private String targetDimension;
    private String verdict;
    private Integer totalTests;
    private Integer passedTests;
    private Integer failedTests;
    private Integer blockedTests;
    private Long durationMs;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    private String executedBy;
    private String summary;
    private List<AcceptanceExecutionDto> executions;
}

