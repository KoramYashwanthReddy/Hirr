package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationTimelineEventResponse {

    private Long id;
    private Long escalationId;
    private String eventType;
    private String previousState;
    private String newState;
    private String summary;
    private String actorId;
    private String actorName;
    private String actorRole;
    private LocalDateTime createdAt;
}

