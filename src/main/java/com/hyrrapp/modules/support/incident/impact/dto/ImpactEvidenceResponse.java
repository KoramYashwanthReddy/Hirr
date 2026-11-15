package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImpactEvidenceResponse {

    private Long id;
    private Long assessmentId;
    private String evidenceType;
    private String evidenceReference;
    private String description;
    private String verificationStatus;
    private String verifiedById;
    private LocalDateTime verifiedAt;
    private String createdById;
    private String createdByName;
    private LocalDateTime createdAt;
}

