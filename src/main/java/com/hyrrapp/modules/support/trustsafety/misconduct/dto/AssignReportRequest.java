package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssignReportRequest {

    @NotBlank(message = "Investigator ID is required")
    private String assignedInvestigatorId;

    @NotBlank(message = "Investigator name is required")
    private String assignedInvestigatorName;
}

