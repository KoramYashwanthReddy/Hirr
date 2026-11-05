package com.hyrrapp.modules.billing.enforcement.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeatureUsageDto {

    private String featureKey;
    private boolean entitled;
    private String type; // BOOLEAN, METERED, SEAT
    private Boolean isUnlimited;
    private Long quotaLimit;
    private Long committedUsage;
    private Long activeReservedUsage;
    private Long effectiveUsage;
    private Long remainingUnits;
    private Instant periodStart;
    private Instant periodEnd;
    private Long resetCountdownSeconds;
}

