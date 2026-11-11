package com.hyrrapp.modules.fraudqueue.dto;

import com.hyrrapp.modules.fraudqueue.model.DecisionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaseDecisionDto {
    private Long id;
    private Long caseId;
    private String decisionReference;
    private DecisionType decisionType;
    private String rationale;
    private String evidenceConsidered;
    private String decisionNotes;
    private Long decidedByUserId;
    private LocalDateTime decidedAt;
}

