package com.hyrrapp.modules.support.sla.compliance.investigation.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignInvestigatorRequest {

    @NotNull(message = "Investigator ID is required")
    private Long investigatorId;

    private String investigatorName;
    private String reason;
}

