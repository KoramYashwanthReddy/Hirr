package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaseAssociationResponse {

    private String associationId;
    private Long problemId;
    private String caseId;
    private String caseReference;
    private String caseTitle;
    private String relationshipType;
    private String rationale;
    private String associatedById;
    private String associatedByName;
    private LocalDateTime createdAt;
}
