package com.hyrrapp.common.resilience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResilienceEventDto {
    private String eventId;
    private String eventType;
    private String dependencyId;
    private String failureType;
    private Long durationMs;
    private String details;
    private String correlationId;
    private String actor;
    private OffsetDateTime createdAt;
}

