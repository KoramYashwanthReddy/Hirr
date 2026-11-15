package com.hyrrapp.common.financial.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveDiscrepancyRequest {

    @NotBlank(message = "resolutionNotes is required")
    private String resolutionNotes;

    @Builder.Default
    private String targetOutcome = "RESOLVED";

    private String adjustmentReference;
}

