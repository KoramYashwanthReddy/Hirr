package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentPublicationAuditRecordResponse {

    private Long id;
    private Long incidentId;
    private Long communicationId;
    private Long recoveryUpdateId;
    private String actionType;
    private String description;
    private String previousState;
    private String newState;
    private String actorUserId;
    private String actorName;
    private String actorRole;
    private String ipAddress;
    private LocalDateTime createdAt;
}

