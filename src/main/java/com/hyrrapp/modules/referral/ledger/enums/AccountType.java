package com.hyrrapp.modules.referral.ledger.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AccountType {
    ASSET(EntryDirection.DEBIT),
    LIABILITY(EntryDirection.CREDIT),
    EQUITY(EntryDirection.CREDIT),
    REVENUE(EntryDirection.CREDIT),
    EXPENSE(EntryDirection.DEBIT);

    private final EntryDirection normalBalanceDirection;

    public EntryDirection getNormalBalance() {
        return normalBalanceDirection;
    }
}

