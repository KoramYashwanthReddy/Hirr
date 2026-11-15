package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssociateAffectedCompanyRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    @Builder.Default
    private String associationStatus = "PROVISIONAL"; // CONFIRMED, PROVISIONAL

    @NotBlank(message = "Inclusion basis is required")
    private String inclusionBasis;

    @Builder.Default
    private String assessmentSource = "INTERNAL_TELEMETRY";
}

