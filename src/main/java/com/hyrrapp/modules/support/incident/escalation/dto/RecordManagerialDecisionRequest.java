package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordManagerialDecisionRequest {

    private Long escalationId;

    private Long complaintId;

    @NotBlank(message = "Decision type is required")
    private String decisionType;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Rationale is required")
    private String rationale;

    private String followUpRequirements;

    private String evidenceReferences;

    private Long supersedesDecisionId;
}

