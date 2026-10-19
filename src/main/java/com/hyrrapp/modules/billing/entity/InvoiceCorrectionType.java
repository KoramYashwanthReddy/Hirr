package com.hyrrapp.modules.billing.entity;

/**
 * Correction type when an issued invoice is legally or administratively rectified.
 */
public enum InvoiceCorrectionType {
    NONE,
    CREDIT_NOTE,
    VOID_AND_REISSUE,
    REPLACEMENT
}
