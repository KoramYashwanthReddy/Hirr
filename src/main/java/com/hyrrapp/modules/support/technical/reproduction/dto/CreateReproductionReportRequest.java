package com.hyrrapp.modules.support.technical.reproduction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReproductionReportRequest {

    @NotBlank(message = "caseId is required")
    private String caseId;

    @NotBlank(message = "title is required")
    @Size(max = 255)
    private String title;

    @NotBlank(message = "problemSummary is required")
    private String problemSummary;

    private String preconditions;

    @Builder.Default
    private String frequency = "ALWAYS";

    @Builder.Default
    private String severity = "MEDIUM";

    @Builder.Default
    private String environment = "PRODUCTION";

    private String appVersion;

    private String suspectedComponent;

    private String assignedInvestigatorId;

    private String assignedInvestigatorName;

    private List<CreateReproductionStepRequest> steps;
}

