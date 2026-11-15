package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemoveAffectedCompanyRequest {

    @NotBlank(message = "Removal reason is required for auditable company disassociation")
    private String removalReason;
}

