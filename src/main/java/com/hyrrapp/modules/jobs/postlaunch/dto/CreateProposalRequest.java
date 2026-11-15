package com.hyrrapp.modules.jobs.postlaunch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProposalRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title cannot exceed 200 characters")
    private String title;

    @NotBlank(message = "Problem statement is required")
    @Size(max = 4000, message = "Problem statement cannot exceed 4000 characters")
    private String problemStatement;

    @NotBlank(message = "Supporting evidence is required")
    @Size(max = 2000, message = "Supporting evidence cannot exceed 2000 characters")
    private String supportingEvidence;

    @NotBlank(message = "Affected functionality is required")
    @Size(max = 100, message = "Affected functionality cannot exceed 100 characters")
    private String affectedFunctionality;

    @NotBlank(message = "Expected benefit is required")
    @Size(max = 2000, message = "Expected benefit cannot exceed 2000 characters")
    private String expectedBenefit;

    @NotBlank(message = "Proposed change is required")
    @Size(max = 4000, message = "Proposed change cannot exceed 4000 characters")
    private String proposedChange;

    @NotBlank(message = "Risk assessment is required")
    @Size(max = 2000, message = "Risk assessment cannot exceed 2000 characters")
    private String riskAssessment;

    @NotBlank(message = "Acceptance criteria is required")
    @Size(max = 2000, message = "Acceptance criteria cannot exceed 2000 characters")
    private String acceptanceCriteria;
}

