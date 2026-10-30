package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.FinalHiringReadinessStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreHireReadinessEvaluationDto {

    private Long workflowId;
    private Long applicationId;
    private Long candidateId;
    private Long companyId;
    private FinalHiringReadinessStatus readinessStatus;
    private Boolean isReadyForFinalConfirmation;
    private Integer totalCases;
    private Integer mandatoryCases;
    private Integer verifiedMandatoryCases;
    private Integer waivedMandatoryCases;
    private Integer failedCases;
    private Integer pendingCases;
    private List<String> blockers;
    private List<String> pendingRequirements;
    private LocalDateTime evaluationTimestamp;
}

