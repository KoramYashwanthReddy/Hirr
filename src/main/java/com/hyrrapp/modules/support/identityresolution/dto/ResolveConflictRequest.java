package com.hyrrapp.modules.support.identityresolution.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveConflictRequest {
    @NotBlank(message = "action is required (LINK_TO_CLAIMANT, REJECT_CLAIM, MAINTAIN_EXISTING)")
    private String action;

    @NotBlank(message = "resolutionNotes is required")
    private String resolutionNotes;
}

