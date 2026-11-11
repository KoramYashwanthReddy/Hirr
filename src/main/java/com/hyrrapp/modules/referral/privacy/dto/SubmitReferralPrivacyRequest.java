package com.hyrrapp.modules.referral.privacy.dto;

import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestType;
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
public class SubmitReferralPrivacyRequest {

    @NotNull(message = "requestType is required")
    private ReferralPrivacyRequestType requestType;

    private Long companyId;

    private String reason;

    private String idempotencyKey;
}

