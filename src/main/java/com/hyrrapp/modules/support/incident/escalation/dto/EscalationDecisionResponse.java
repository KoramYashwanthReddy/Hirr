package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationDecisionResponse {

    private Long id;
    private String decisionReference;
    private Long escalationId;
    private Long complaintId;
    private String decisionType;
    private String title;
    private String rationale;
    private String followUpRequirements;
    private String evidenceReferences;
    private String decisionStatus;
    private Long supersededById;
    private String decisionMakerId;
    private String decisionMakerName;
    private String decisionMakerRole;
    private LocalDateTime createdAt;
}

