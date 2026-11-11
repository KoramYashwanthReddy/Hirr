package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.WalletProvisioningSource;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProvisionCreditWalletRequest {

    @NotNull(message = "Account type is required")
    private HirrCreditAccountType accountType;

    private Long ownerUserId;

    private Long companyId;

    private String platformWalletCode;

    @Builder.Default
    private String walletPurpose = "GENERAL_CREDITS";

    private String policyReference;

    @Builder.Default
    private WalletProvisioningSource provisioningSource = WalletProvisioningSource.ADMIN_PROVISIONING;

    private String reason;
}

