package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HypothesisResponse {

    private Long hypothesisId;
    private String hypothesisReference;
    private Long problemId;
    private Integer hypothesisOrder;
    private String summary;
    private String detailedExplanation;
    private String suspectedComponent;
    private String proposedFailureMechanism;
    private String supportingEvidence;
    private String contradictingEvidence;
    private String status;
    private String investigatorId;
    private String investigatorName;
    private String decisionRationale;
    private LocalDateTime confirmedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
