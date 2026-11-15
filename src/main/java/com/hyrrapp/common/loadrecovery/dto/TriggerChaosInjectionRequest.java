package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerChaosInjectionRequest {
    private String experimentId;
    private String targetComponent;
    private String failureType;
    private Long durationMs;
    private String environmentConfirmation;
}

