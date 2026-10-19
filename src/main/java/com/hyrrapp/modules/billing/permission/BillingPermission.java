package com.hyrrapp.modules.billing.permission;

import lombok.Getter;

@Getter
public enum BillingPermission {

    // --- Visibility ---
    BILLING_OVERVIEW_VIEW("Visibility", "View billing overview dashboard, summaries, and health metrics", false),
    BILLING_PROFILE_VIEW("Visibility", "View company legal and billing contact details", false),
    BILLING_MEMBERS_VIEW("Visibility", "View team members with billing or seat access", false),
    BILLING_SUBSCRIPTION_VIEW("Visibility", "View current subscription details, status, and renewal dates", false),
    BILLING_PAYMENT_HISTORY_VIEW("Visibility", "View past payment transactions and settlement receipts", false),
    BILLING_INVOICE_VIEW("Visibility", "View organization invoices and statements", false),
    BILLING_INVOICE_DOWNLOAD("Visibility", "Download tax invoice PDFs and attachments", false),
    BILLING_REFUND_VIEW("Visibility", "View submitted refund requests and outcomes", false),
    BILLING_CREDIT_LEDGER_VIEW("Visibility", "View credit balance and ledger adjustments", false),
    BILLING_USAGE_VIEW("Visibility", "View metered usage consumption and quota limits", false),

    // --- Profile Administration ---
    BILLING_PROFILE_UPDATE("Profile Administration", "Update organization billing address and details", true),
    BILLING_CONTACT_UPDATE("Profile Administration", "Update invoice recipient emails and billing notification contacts", false),
    BILLING_TAX_PROFILE_UPDATE("Profile Administration", "Update GSTIN, VAT, or TAX ID legal registrations", true),
    BILLING_NOTIFICATION_SETTINGS_UPDATE("Profile Administration", "Update dunning, renewal, and usage alert preferences", false),

    // --- Subscription Operations ---
    BILLING_SUBSCRIPTION_CHANGE("Subscription Operations", "Switch subscription plan tier or interval", true),
    BILLING_PLAN_UPGRADE("Subscription Operations", "Upgrade organization subscription plan", true),
    BILLING_PLAN_DOWNGRADE("Subscription Operations", "Downgrade organization subscription plan", true),
    BILLING_SUBSCRIPTION_CANCEL("Subscription Operations", "Cancel subscription or disable auto-renewal", true),
    BILLING_SUBSCRIPTION_RENEWAL_MANAGE("Subscription Operations", "Schedule or expedite subscription renewal", false),

    // --- Financial Operations ---
    BILLING_REFUND_REQUEST("Financial Operations", "Initiate a customer refund request", false),
    BILLING_REFUND_APPROVE("Financial Operations", "Approve and settle an authorized refund", true),
    BILLING_CREDIT_ADJUST("Financial Operations", "Apply credit adjustments or promotional credits", true),
    BILLING_FINANCIAL_EXPORT("Financial Operations", "Export financial transactions and reconciliation statements", false),

    // --- Delegated Administration ---
    BILLING_PERMISSIONS_VIEW("Delegated Administration", "View organization delegated billing permission assignments", false),
    BILLING_PERMISSIONS_MANAGE("Delegated Administration", "Grant, modify, or revoke delegated billing permissions", true),
    BILLING_AUDIT_VIEW("Delegated Administration", "View immutable billing authorization audit logs", false),
    BILLING_ACCOUNT_OWNERSHIP_TRANSFER("Delegated Administration", "Initiate transfer of company billing ownership", true),

    // --- Enterprise Contracts ---
    CONTRACT_VIEW("Enterprise Contracts", "View company enterprise contracts, commercial terms, and versions", false),
    CONTRACT_MANAGE("Enterprise Contracts", "Manage company enterprise contracts, initiate reviews, and manage documents", true),
    CONTRACT_APPROVE("Enterprise Contracts", "Approve and authorize company enterprise commercial terms", true),

    // --- Subscription Exceptions & Overrides ---
    EXCEPTION_VIEW("Subscription Exceptions", "View company subscription overrides and exceptions", false),
    EXCEPTION_MANAGE("Subscription Exceptions", "Request, edit, or submit subscription exceptions", false),
    EXCEPTION_APPROVE("Subscription Exceptions", "Review, approve, reject, or revoke subscription exceptions", true);

    private final String category;
    private final String description;
    private final boolean highRisk;

    BillingPermission(String category, String description, boolean highRisk) {
        this.category = category;
        this.description = description;
        this.highRisk = highRisk;
    }
}
