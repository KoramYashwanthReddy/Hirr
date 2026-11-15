package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCommunicationApprovalResponse {

    private Long id;
    private Long communicationId;
    private Integer versionNumber;
    private String decision;
    private String reviewerUserId;
    private String reviewerName;
    private String reviewerRole;
    private String decisionNotes;
    private LocalDateTime decidedAt;
}

