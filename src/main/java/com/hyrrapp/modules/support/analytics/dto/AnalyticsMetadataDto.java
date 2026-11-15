package com.hyrrapp.modules.support.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsMetadataDto {
    private String reportingTimezone;
    private Instant periodStart;
    private Instant periodEnd;
    private Instant dataFreshnessTimestamp;
    private long excludedMissingRecordsCount;
    private long totalEvaluatedRecords;
    private String activeScope;
    private List<String> supportedMetrics;
}

