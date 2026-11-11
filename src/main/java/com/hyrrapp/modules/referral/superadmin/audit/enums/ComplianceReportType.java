package com.hyrrapp.modules.referral.superadmin.audit.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Types of compliance audit reports supported by Module 88.
 */
@Getter
@RequiredArgsConstructor
public enum ComplianceReportType {

    REFERRAL_LIFECYCLE_AUDIT(
            "Referral Lifecycle Compliance Audit",
            "Chronological evaluation of referral submissions, status transitions, qualification, and rejections."
    ),
    CREDIT_FINANCIAL_AUDIT(
            "Hirr Credits Financial & Ledger Audit",
            "Comprehensive audit of credit awards, redemptions, reservations, reversals, and authorized adjustments."
    ),
    PRIVILEGED_ACCESS_AUDIT(
            "Administrative Privileged Action Audit",
            "Record of administrator decisions, overrides, investigations, and high-privilege access events."
    ),
    DISPUTE_ADJUSTMENT_AUDIT(
            "Referral Dispute & Credit Adjustment Audit",
            "Audit of all candidate/referrer grievances, review decisions, rationales, and authorized ledger adjustments."
    ),
    POLICY_AND_EMERGENCY_CONTROL_AUDIT(
            "Governance Policy & Emergency Control Audit",
            "Audit of global referral configuration changes, policy publications, and emergency kill-switch toggles."
    ),
    RECONCILIATION_EXCEPTION_AUDIT(
            "Financial Reconciliation Exception Audit",
            "Record of detected ledger discrepancies, flagged accounts, and operational review outcomes."
    );

    private final String displayName;
    private final String description;
}

