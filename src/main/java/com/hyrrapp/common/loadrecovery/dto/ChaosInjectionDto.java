package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChaosInjectionDto {
    private String injectionId;
    private String experimentId;
    private String targetComponent;
    private String failureType;
    private String status;
    private Long durationMs;
    private String observedImpact;
    private String recoveryBehavior;
    private Boolean dataIntegrityVerified;
    private OffsetDateTime injectedAt;
}

