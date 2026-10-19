package com.hyrrapp.modules.billing.entity;

/**
 * Origin of an invoice delivery trigger (system automatic vs admin/user resend).
 */
public enum InvoiceDeliveryTriggerType {
    AUTOMATIC,
    MANUAL_RESEND
}
