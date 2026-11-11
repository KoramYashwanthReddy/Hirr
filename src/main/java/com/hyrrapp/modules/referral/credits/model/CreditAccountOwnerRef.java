package com.hyrrapp.modules.referral.credits.model;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Immutable domain value object representing validated server-side ownership of a Hirr Credits account/wallet
 * (Module 56 Section 5 & Module 60 Section 5).
 */
@Getter
@EqualsAndHashCode
public final class CreditAccountOwnerRef {

    private final HirrCreditAccountType accountType;
    private final Long ownerUserId;
    private final Long companyId;
    private final String platformWalletCode;

    private CreditAccountOwnerRef(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            String platformWalletCode
    ) {
        this.accountType = accountType;
        this.ownerUserId = ownerUserId;
        this.companyId = companyId;
        this.platformWalletCode = platformWalletCode;
    }

    public static CreditAccountOwnerRef forIndividual(Long userId) {
        if (userId == null || userId <= 0) {
            throw new ReferralDomainException("ERR_INVALID_INDIVIDUAL_CREDIT_OWNER",
                    "Individual credit account requires a valid positive ownerUserId");
        }
        return new CreditAccountOwnerRef(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, userId, null, null);
    }

    public static CreditAccountOwnerRef forCompany(Long companyId) {
        if (companyId == null || companyId <= 0) {
            throw new ReferralDomainException("ERR_INVALID_COMPANY_CREDIT_OWNER",
                    "Company credit account requires a valid positive companyId");
        }
        return new CreditAccountOwnerRef(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, null, companyId, null);
    }

    public static CreditAccountOwnerRef forPlatform(String platformWalletCode) {
        if (platformWalletCode == null || platformWalletCode.isBlank()) {
            throw new ReferralDomainException("ERR_INVALID_PLATFORM_WALLET_CODE",
                    "Platform promotional wallet requires a non-blank platformWalletCode");
        }
        return new CreditAccountOwnerRef(
                HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE,
                null,
                null,
                platformWalletCode.trim().toUpperCase()
        );
    }

    public static CreditAccountOwnerRef of(HirrCreditAccountType accountType, Long ownerUserId, Long companyId) {
        return of(accountType, ownerUserId, companyId, null);
    }

    public static CreditAccountOwnerRef of(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            String platformWalletCode
    ) {
        if (accountType == null) {
            throw new ReferralDomainException("ERR_CREDIT_ACCOUNT_TYPE_REQUIRED", "Credit account type is required");
        }
        return switch (accountType) {
            case INDIVIDUAL_CREDIT_ACCOUNT -> {
                if (ownerUserId == null || ownerUserId <= 0) {
                    throw new ReferralDomainException("ERR_INVALID_INDIVIDUAL_CREDIT_OWNER",
                            "INDIVIDUAL_CREDIT_ACCOUNT requires a valid positive ownerUserId");
                }
                if (companyId != null) {
                    throw new ReferralDomainException("ERR_CREDIT_OWNERSHIP_AMBIGUITY",
                            "INDIVIDUAL_CREDIT_ACCOUNT must not be bound to a companyId; individual and company credits are non-interchangeable");
                }
                if (platformWalletCode != null && !platformWalletCode.isBlank()) {
                    throw new ReferralDomainException("ERR_CREDIT_OWNERSHIP_AMBIGUITY",
                            "INDIVIDUAL_CREDIT_ACCOUNT must not specify a platformWalletCode");
                }
                yield new CreditAccountOwnerRef(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, ownerUserId, null, null);
            }
            case COMPANY_CREDIT_ACCOUNT -> {
                if (companyId == null || companyId <= 0) {
                    throw new ReferralDomainException("ERR_INVALID_COMPANY_CREDIT_OWNER",
                            "COMPANY_CREDIT_ACCOUNT requires a valid positive companyId");
                }
                if (platformWalletCode != null && !platformWalletCode.isBlank()) {
                    throw new ReferralDomainException("ERR_CREDIT_OWNERSHIP_AMBIGUITY",
                            "COMPANY_CREDIT_ACCOUNT must not specify a platformWalletCode");
                }
                yield new CreditAccountOwnerRef(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, ownerUserId, companyId, null);
            }
            case PLATFORM_PROMOTIONAL_SOURCE -> {
                if (ownerUserId != null || companyId != null) {
                    throw new ReferralDomainException("ERR_CREDIT_OWNERSHIP_AMBIGUITY",
                            "PLATFORM_PROMOTIONAL_SOURCE wallet cannot be owned by an individual user or company");
                }
                String normalizedCode = (platformWalletCode != null && !platformWalletCode.isBlank())
                        ? platformWalletCode.trim().toUpperCase()
                        : "PLATFORM_PROMO_PRIMARY";
                yield new CreditAccountOwnerRef(HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE, null, null, normalizedCode);
            }
        };
    }

    public boolean canTransferCreditsTo(CreditAccountOwnerRef targetOwner, boolean explicitPolicyApproved) {
        if (targetOwner == null || !explicitPolicyApproved) {
            return false;
        }
        if (!this.accountType.isInterchangeableWith(targetOwner.accountType)) {
            return false;
        }
        if (this.accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            return this.companyId != null && this.companyId.equals(targetOwner.companyId);
        }
        return false;
    }
}
