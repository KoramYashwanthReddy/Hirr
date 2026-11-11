package com.hyrrapp.modules.referral.interviewreward.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveInterviewRewardRequest {

    /**
     * Decision: APPROVE (moves to ELIGIBLE) or REJECT (moves to INELIGIBLE).
     */
    @NotBlank(message = "decision is required ('APPROVE' or 'REJECT')")
    private String decision;

    @NotBlank(message = "resolutionNotes are required")
    private String resolutionNotes;
}

