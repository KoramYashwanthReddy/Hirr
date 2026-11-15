package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationPlanResponse {

    private Long id;
    private String planReference;
    private Long resolutionId;
    private String title;
    private String objective;
    private String scope;
    private String verificationMethod;
    private String environment;
    private String targetVersion;
    private String preconditions;
    private String responsibleVerifierId;
    private String responsibleVerifierName;
    private String status;
    private Integer mandatoryCriteriaCount;
    private Integer passedCriteriaCount;
    private Integer failedCriteriaCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<VerificationCriterionResponse> criteria;
}

