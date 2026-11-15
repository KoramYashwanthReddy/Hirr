package com.hyrrapp.modules.support.escalation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class EscalationHistoryDto {

    private String id;
    private String escalationId;
    private String ticketReference;
    private int levelNumber;
    private EscalationState fromStatus;
    private EscalationState toStatus;
    private EscalationActionType actionType;
    private String actorId;
    private String actorRole;
    private String reason;
    private String details;
    private Instant recordedAt;
}

