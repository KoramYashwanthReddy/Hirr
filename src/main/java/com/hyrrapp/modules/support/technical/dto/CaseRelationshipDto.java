package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaseRelationshipDto {

    private Long id;
    private String relationshipId;
    private String sourceCaseId;
    private String sourceCaseReference;
    private String targetCaseId;
    private String targetCaseReference;
    private String targetCaseTitle;
    private String targetCaseStatus;
    private String relationshipType;
    private String notes;
    private String createdBy;
    private LocalDateTime createdAt;
}

