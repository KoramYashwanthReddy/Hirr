package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentRelationshipResponse {

    private Long id;
    private String relationshipId;
    private Long sourceIncidentId;
    private String sourceIncidentReference;
    private Long targetIncidentId;
    private String targetIncidentReference;
    private String relationshipType;
    private String rationale;
    private String createdById;
    private String createdByName;
    private LocalDateTime createdAt;
}

