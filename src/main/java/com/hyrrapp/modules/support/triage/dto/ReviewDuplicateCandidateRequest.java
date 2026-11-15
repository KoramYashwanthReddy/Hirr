package com.hyrrapp.modules.support.triage.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewDuplicateCandidateRequest {
    @NotBlank(message = "decision is required (CONFIRMED_DUPLICATE, NOT_DUPLICATE, DISMISSED)")
    private String decision;

    private String reviewNotes;
}

