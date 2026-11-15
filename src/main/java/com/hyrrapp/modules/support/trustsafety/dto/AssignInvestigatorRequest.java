package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssignInvestigatorRequest {

    @NotBlank(message = "New investigator ID is required")
    private String newInvestigatorId;

    private String newInvestigatorName;

    private String newTeamId;

    private String assignmentReason;

    private Boolean acknowledgeConflictOverride;

    private String conflictOverrideReason;
}

