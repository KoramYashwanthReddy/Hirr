package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssessmentHistoryResponse {

    private Long id;
    private Long assessmentId;
    private String actionType;
    private String previousStatus;
    private String newStatus;
    private String changeSummary;
    private String actorId;
    private String actorName;
    private String actorRole;
    private LocalDateTime createdAt;
}

