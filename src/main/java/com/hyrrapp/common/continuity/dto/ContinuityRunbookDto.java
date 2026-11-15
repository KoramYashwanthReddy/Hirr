package com.hyrrapp.common.continuity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContinuityRunbookDto {
    private Long id;
    private String runbookId;
    private String title;
    private String scenarioCode;
    private String triggerConditions;
    private String preconditions;
    private String requiredRoles;
    private String executionStepsJson;
    private String validationChecksJson;
    private String abortCriteria;
    private String escalationContacts;
    private Instant createdAt;
}
