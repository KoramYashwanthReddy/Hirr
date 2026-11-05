package com.hyrrapp.notification.capacity.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaturationCheckResultDto {

    private boolean isSaturated;
    private String saturationSeverity; // NORMAL, ELEVATED, WARNING, CRITICAL
    private boolean cpuSaturated;
    private boolean memorySaturated;
    private boolean dbPoolSaturated;
    private boolean queueBacklogSaturated;
    private boolean redisDegraded;
    private String recommendedAction;
    private Instant timestamp;

    @Builder.Default
    private List<String> triggeredSignals = new ArrayList<>();
}

