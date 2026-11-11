package com.hyrrapp.modules.referral.privacy.dto;

import com.hyrrapp.modules.referral.privacy.enums.ReferralLegalHoldScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplyLegalHoldRequest {

    @NotNull(message = "scope is required")
    private ReferralLegalHoldScope scope;

    @NotNull(message = "targetId is required")
    private Long targetId;

    @NotBlank(message = "reason is required")
    private String reason;
}

