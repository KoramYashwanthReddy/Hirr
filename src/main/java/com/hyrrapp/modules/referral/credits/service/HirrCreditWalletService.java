package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.WalletProvisioningSource;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Authoritative service for Hirr Credits wallet identity, ownership validation,
 * lifecycle management, and account provisioning (Module 60).
 *
 * Strictly forbids direct arbitrary balance mutation or currency-to-credit conversion.
 */
public interface HirrCreditWalletService {

    HirrCreditWalletSummaryDto provisionWallet(
            ProvisionCreditWalletRequest request,
            Authentication authentication
    );

    HirrCreditWalletSummaryDto provisionIndividualWallet(
            Long userId,
            WalletProvisioningSource source,
            Authentication authentication
    );

    HirrCreditWalletSummaryDto provisionCompanyWallet(
            Long companyId,
            WalletProvisioningSource source,
            Authentication authentication
    );

    HirrCreditWalletSummaryDto provisionPlatformPromotionalWallet(
            String platformWalletCode,
            String walletPurpose,
            String reason,
            Authentication authentication
    );

    HirrCreditWalletSummaryDto getMyIndividualWallet(Authentication authentication);

    HirrCreditWalletSummaryDto getIndividualWallet(Long userId, Authentication authentication);

    HirrCreditWalletSummaryDto getCompanyWallet(Long companyId, Authentication authentication);

    HirrCreditWalletSummaryDto getPlatformWallet(String platformWalletCode, Authentication authentication);

    HirrCreditWalletSummaryDto getWalletByReference(String walletReference, Authentication authentication);

    List<HirrCreditWalletSummaryDto> listPlatformWallets(Authentication authentication);

    HirrCreditWalletSummaryDto transitionWalletStatus(
            String walletReference,
            TransitionCreditWalletStatusRequest request,
            Authentication authentication
    );

    WalletBackfillResultDto backfillEligibleWallets(
            BackfillCreditWalletsRequest request,
            Authentication authentication
    );

    HirrCreditWalletSummaryDto validateWalletForCreditOperation(
            String walletReference,
            HirrCreditAccountType expectedAccountType,
            Long expectedOwnerUserId,
            Long expectedCompanyId,
            boolean writeOperation,
            Authentication authentication
    );

    /**
     * Module 76: Candidate Referral Rewards Status View.
     * Retrieves the authenticated candidate's referral reward statuses with safe user-facing labels and enriched context.
     */
    org.springframework.data.domain.Page<CandidateCreditRewardDto> getMyCreditRewards(
            String statusFilter,
            org.springframework.data.domain.Pageable pageable,
            Authentication authentication
    );
}

