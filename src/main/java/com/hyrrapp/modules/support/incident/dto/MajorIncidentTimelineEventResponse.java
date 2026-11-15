package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentTimelineEventResponse {

    private Long id;
    private Long incidentId;
    private String incidentReference;
    private String eventType;
    private String eventSummary;
    private String structuredPayload;
    private String actorId;
    private String actorName;
    private String actorRole;
    private LocalDateTime occurredAt;
}

