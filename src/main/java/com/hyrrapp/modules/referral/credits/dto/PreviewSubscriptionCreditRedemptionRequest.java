package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.SubscriptionRedemptionOperationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PreviewSubscriptionCreditRedemptionRequest {
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;
    private Long planId;
    private String planCode;
    private SubscriptionRedemptionOperationType operationType;
    private String correlationId;
}

