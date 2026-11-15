package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCommunicationVersionResponse {

    private Long id;
    private Long communicationId;
    private Integer versionNumber;
    private String title;
    private String messageBody;
    private String visibility;
    private String intendedAudience;
    private String changeSummary;
    private String authorUserId;
    private String authorName;
    private LocalDateTime createdAt;
}

