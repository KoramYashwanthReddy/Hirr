package com.hyrrapp.modules.support.sla.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaPolicyResolutionResultDto {

    private SlaResolutionOutcome outcome;
    private SlaPolicyDto matchedPolicy;
    private Integer policyVersion;
    private String resolutionRationale;
    private Instant evaluatedAt;
}

