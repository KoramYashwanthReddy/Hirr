package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationEventItemDto {
    private Long id;
    private String eventId;
    private String featureKey;
    private String environmentKey;
    private String outcome;
    private String reasonCode;
    private String reason;
    private long latencyMs;
    private Long companyId;
    private Long rolloutId;
    private Instant evaluatedAt;
}
