package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveTransactionInvestigationRequest {

    @NotBlank(message = "outcome is required")
    private String outcome;

    @NotBlank(message = "summary is required")
    private String summary;

    private String escalationDepartment;
}

