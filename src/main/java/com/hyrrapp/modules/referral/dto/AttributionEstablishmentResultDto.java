package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.AttributionOutcome;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttributionEstablishmentResultDto {
    private AttributionOutcome outcome;
    private String message;
    private ReferralAttributionDto attribution;
    private Long preservedOriginalReferrerId;
    private LocalDateTime firstInteractionAt;
}

