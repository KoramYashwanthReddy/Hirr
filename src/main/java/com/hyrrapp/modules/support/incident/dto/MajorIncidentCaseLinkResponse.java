package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentCaseLinkResponse {

    private Long id;
    private String linkId;
    private Long incidentId;
    private String caseId;
    private String caseReference;
    private String caseTitle;
    private String caseType;
    private String caseStatus;
    private String casePriority;
    private String associationRationale;
    private Boolean isPrimary;
    private String associatedById;
    private String associatedByName;
    private LocalDateTime associatedAt;
}

