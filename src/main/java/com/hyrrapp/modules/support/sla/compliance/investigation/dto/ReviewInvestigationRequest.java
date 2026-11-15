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
public class ReviewInvestigationRequest {

    @NotNull(message = "Review decision is required")
    private ReviewDecision decision;

    private String notes;
}

