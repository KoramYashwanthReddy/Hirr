package com.hyrrapp.modules.velocity.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralVelocityMetricsDto {

    private long totalEvents;
    private long throttledEvents;
    private long blockedEvents;
    private long riskReferredEvents;
    private long activeEnforcements;
    private Map<String, Long> eventsByActivity;
}

