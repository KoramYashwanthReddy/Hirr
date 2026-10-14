package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateWorkflowDraftRequest {
    @NotBlank(message = "Workflow key is required")
    private String workflowKey;

    @NotBlank(message = "Workflow name is required")
    private String name;

    private String description;

    private String changeSummary;

    private List<WorkflowStageDefinitionDto> stages;
}
