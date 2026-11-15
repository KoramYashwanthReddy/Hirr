package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncidentActionDto {

    private Long id;
    private String actionReference;
    private String incidentReference;
    private String actionType;
    private String targetResource;
    private String requestedBy;
    private String executionStatus;
    private String executionResult;
    private OffsetDateTime executedAt;
    private OffsetDateTime createdAt;
}

