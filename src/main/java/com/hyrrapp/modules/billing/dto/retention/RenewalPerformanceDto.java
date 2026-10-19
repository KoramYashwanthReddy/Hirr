package com.hyrrapp.modules.billing.dto.retention;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RenewalPerformanceDto {
    private String period;
    private long renewalsDue;
    private long renewalsSucceeded;
    private long renewalsFailed;
    private long renewalsInGrace;
    private long renewalsRecovered;

    private double renewalSuccessRate;
    private double renewalFailureRate;
    private double renewalRecoveryRate;

    @Builder.Default
    private Map<String, Long> renewalsByPlan = new HashMap<>();

    @Builder.Default
    private Map<String, Long> renewalsByInterval = new HashMap<>();
}
