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
public class CorrectiveActionHistoryDto {

    private String id;
    private String actionId;
    private String actionType;
    private CorrectiveActionStatus fromStatus;
    private CorrectiveActionStatus toStatus;
    private Long actorId;
    private String actorName;
    private String notes;
    private Instant recordedAt;
}

