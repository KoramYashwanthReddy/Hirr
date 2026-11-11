package com.hyrrapp.modules.referral.ledger.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum StandardAccountCode {
    CASH_ESCROW_CLEARING("1010-CASH-ESCROW", "Cash & Escrow Clearing Account"),
    COMPANY_REFERRAL_LIABILITY("2010-COMPANY-REFERRAL-FUNDS", "Company Referral Funds Liability"),
    REWARD_PAYABLE("2020-REWARD-PAYABLE", "Referral Reward Payable"),
    WITHHOLDING_TAX_PAYABLE("2030-WITHHOLDING-TAX-PAYABLE", "Tax Withholding Payable"),
    PLATFORM_COMMISSION_REVENUE("4010-COMMISSION-REVENUE", "Platform Commission Revenue"),
    REFERRAL_BOUNTY_EXPENSE("5010-REFERRAL-BOUNTY-EXPENSE", "Referral Bounty Expense");

    private final String code;
    private final String defaultName;

    public static StandardAccountCode fromCode(String code) {
        if (code == null) return null;
        String clean = code.trim();
        for (StandardAccountCode acct : values()) {
            if (acct.getCode().equalsIgnoreCase(clean)) {
                return acct;
            }
        }
        for (StandardAccountCode acct : values()) {
            String prefix = acct.getCode().split("-")[0];
            if (clean.equalsIgnoreCase(prefix) || clean.startsWith(prefix + "-")) {
                return acct;
            }
        }
        return null;
    }
}

