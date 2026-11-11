package com.hyrrapp.modules.referral.lifecycle.dto;

import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AvailableTransitionDto {
    private ReferralTransitionId transitionId;
    private ReferralLifecycleState targetState;
    private String description;
    private boolean requiresReason;
    private boolean prerequisitesSatisfied;
    private String prerequisiteNotes;
}

