package com.hyrrapp.common.operations.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRiskRequest {
    private String title;
    private String riskTitle; // alias
    private String description;
    private String impactAnalysis; // alias
    private String severity;
    private String ownerEmail;
    private String riskOwner; // alias
    private Instant targetResolutionDate;
    private String mitigationPlan;

    public String resolveTitle() {
        if (title != null && !title.isBlank()) return title;
        return riskTitle;
    }

    public String resolveDescription() {
        if (description != null && !description.isBlank()) return description;
        return impactAnalysis;
    }

    public String resolveOwnerEmail() {
        if (ownerEmail != null && !ownerEmail.isBlank()) return ownerEmail;
        return riskOwner;
    }
}
