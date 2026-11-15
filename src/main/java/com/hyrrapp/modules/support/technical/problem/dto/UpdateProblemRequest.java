package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProblemRequest {

    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @Size(max = 1000, message = "Summary must not exceed 1000 characters")
    private String summary;

    private String description;
    private String category;
    private String classification;
    private String severity;
    private String priority;

    private String affectedComponent;
    private String affectedService;
    private String affectedEnvironment;
    private String affectedVersion;

    private String assignedInvestigatorId;
    private String assignedInvestigatorName;
    private String owningTeamId;
    private String owningTeamName;

    private String suspectedRootCause;
    private String resolutionSummary;
}
