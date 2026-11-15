package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProcessProposalRequest {

    private String companyId;

    @NotBlank(message = "title is required")
    private String title;

    @NotBlank(message = "problemStatement is required")
    private String problemStatement;

    @NotBlank(message = "businessJustification is required")
    private String businessJustification;

    @NotBlank(message = "affectedProcess is required")
    private String affectedProcess;

    private String affectedQueueOrTeam;

    @NotBlank(message = "proposedChange is required")
    private String proposedChange;

    @NotBlank(message = "expectedBenefits is required")
    private String expectedBenefits;

    @NotBlank(message = "riskAssessment is required")
    private String riskAssessment;

    private String dependencies;

    @NotBlank(message = "successCriteria is required")
    private String successCriteria;

    private String pilotScope;

    private LocalDate plannedStartDate;

    private LocalDate targetCompletionDate;
}

