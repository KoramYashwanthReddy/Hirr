package com.hyrrapp.modules.support.sla.compliance.action.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCorrectiveActionRequest {

    private String title;
    private String description;
    private CorrectiveActionCategory category;
    private CorrectiveActionPriority priority;
    private Long ownerUserId;
    private String ownerName;
    private String supportingTeamId;
    private String supportingTeamName;
    private Instant dueDate;
}

