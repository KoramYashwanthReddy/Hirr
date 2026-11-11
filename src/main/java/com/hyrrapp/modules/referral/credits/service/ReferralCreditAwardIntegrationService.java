package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;

public interface ReferralCreditAwardIntegrationService {

    ReferralCreditAwardDto issueCreditAward(
            IssueReferralCreditAwardRequest request,
            Authentication authentication
    );

    ReferralCreditAwardDto maturePendingCreditAward(
            MatureReferralCreditAwardRequest request,
            Authentication authentication
    );

    ReferralCreditAwardDto reverseOrCancelCreditAward(
            ReverseReferralCreditAwardRequest request,
            Authentication authentication
    );

    HirrCreditLedgerTransactionDto recordAdminCreditAdjustment(
            AdminCreditAdjustmentRequest request,
            Authentication authentication
    );

    ReferralCreditAwardDto getCreditAwardByReference(
            String creditAwardReference,
            Authentication authentication
    );

    Optional<ReferralCreditAwardDto> findCreditAwardByMonetaryPayableId(Long monetaryPayableId);

    List<ReferralCreditAwardDto> listCreditAwardsBySubmission(
            Long referralSubmissionId,
            Authentication authentication
    );

    List<ReferralCreditAwardDto> listCompanyCreditAwards(
            Long companyId,
            Authentication authentication
    );

    List<ReferralCreditAwardDto> listUserCreditAwards(
            Long userId,
            Authentication authentication
    );

    HirrCreditAccountPositionDto getAccountPosition(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            Authentication authentication
    );

    List<HirrCreditLedgerTransactionDto> listAccountTransactions(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            Authentication authentication
    );
}

