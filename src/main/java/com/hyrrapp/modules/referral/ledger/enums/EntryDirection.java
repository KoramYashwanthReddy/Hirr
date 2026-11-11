package com.hyrrapp.modules.referral.ledger.enums;

public enum EntryDirection {
    DEBIT,
    CREDIT;

    public EntryDirection invert() {
        return this == DEBIT ? CREDIT : DEBIT;
    }
}

