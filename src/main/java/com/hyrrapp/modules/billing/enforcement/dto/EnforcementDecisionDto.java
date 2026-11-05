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
public class EnforcementDecisionDto {

    private boolean allowed;
    private Long tenantId;
    private String featureKey;
    private String reasonCode;
    private String reasonMessage;
    private Long unitsRemaining;
    private Long unitsRequested;
    private Instant resetAt;
    private String correlationId;
}

