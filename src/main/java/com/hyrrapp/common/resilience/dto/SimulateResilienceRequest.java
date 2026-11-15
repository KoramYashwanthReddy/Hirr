package com.hyrrapp.common.resilience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SimulateResilienceRequest {
    private String scenario; // HEALTHY, SLOW_CALL, TIMEOUT, 5XX_ERROR, NON_IDEMPOTENT_MUTATION
    private Long artificialDelayMs;
    private Boolean isIdempotent;
    private Boolean allowFallback;
}

