package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConvertDetectionRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String summary;
    private String description;
    private String category;
    private String severity;
    private String priority;
    private String affectedComponent;
    private String affectedService;
    private String assignedInvestigatorId;
    private String assignedInvestigatorName;
}
