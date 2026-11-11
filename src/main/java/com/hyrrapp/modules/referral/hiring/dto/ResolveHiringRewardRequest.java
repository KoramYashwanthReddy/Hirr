package com.hyrrapp.modules.referral.hiring.dto;

import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResolveHiringRewardRequest {

    @NotNull(message = "decision is required")
    private HiringRewardEligibilityStatus decision;

    @Size(max = 2000)
    private String resolutionNotes;
}

