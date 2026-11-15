package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentContainmentActionDto {
    private Long id;
    private String actionId;
    private String incidentReference;
    private String actionType;
    private String targetType;
    private String targetIdentifier;
    private Long companyId;
    private String status;
    private String reason;
    private String expectedImpact;
    private String executionOutcome;
    private String executedBy;
    private Instant executedAt;
    private Boolean reversed;
    private Instant reversedAt;
    private String reversedBy;
    private Instant createdAt;
}

