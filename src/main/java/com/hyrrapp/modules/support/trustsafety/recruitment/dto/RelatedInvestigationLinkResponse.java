package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RelatedInvestigationLinkResponse {

    private Long id;
    private Long sourceInvestigationId;
    private String sourceInvestigationReference;
    private Long targetInvestigationId;
    private String targetInvestigationReference;
    private String targetInvestigationTitle;
    private String relationshipType;
    private String notes;
    private String createdById;
    private LocalDateTime createdAt;
}

