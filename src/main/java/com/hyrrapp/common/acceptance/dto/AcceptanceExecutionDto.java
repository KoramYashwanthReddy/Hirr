package com.hyrrapp.common.acceptance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcceptanceExecutionDto {
    private String executionId;
    private String campaignId;
    private String dimension;
    private String testName;
    private String targetComponent;
    private String verdict;
    private String measuredMetric;
    private Long latencyMs;
    private String expectedBehavior;
    private String observedBehavior;
    private String evidencePayload;
    private String invariantId;
    private OffsetDateTime executedAt;
}

