package com.hyrrapp.modules.referral.tax.dto;

import com.hyrrapp.modules.referral.tax.enums.RewardTaxCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClassifyRewardTaxRequest {

    @NotBlank(message = "Reward obligation reference is required")
    private String rewardObligationReference;

    @NotNull(message = "Company ID is required")
    private Long companyId;

    private Long campaignId;

    private Long referralId;

    private Long applicationId;

    @NotNull(message = "Recipient user ID is required")
    private Long recipientUserId;

    @NotNull(message = "Gross reward amount is required")
    private BigDecimal grossRewardAmount;

    private BigDecimal platformCommissionAmount;

    @NotBlank(message = "Currency is required")
    private String currency;

    private RewardTaxCategory rewardCategory;

    private LocalDateTime evaluationDate;
}
