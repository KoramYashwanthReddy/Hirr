package com.hyrrapp.modules.referral.privacy.classification;

import com.hyrrapp.common.event.catalog.DataSensitivity;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.List;

/**
 * Authoritative classification of referral and credits data categories (Module 95).
 * Dictates purpose limitation, authorization boundaries, and deletion/anonymization behavior.
 */
@Getter
@RequiredArgsConstructor
public enum ReferralDataClassification {

    PUBLIC_CAMPAIGN_INFO(
            "PUBLIC_CAMPAIGN_INFO",
            DataSensitivity.PUBLIC,
            "referral_campaigns, referral_bounty_rules",
            "Campaign title, description, active dates, reward unit type",
            "Public candidate campaign discovery and job sharing",
            "ANONYMOUS, USER, RECRUITER, ADMIN, SUPER_ADMIN",
            "Retained during active campaign lifecycle; archived post-close",
            "Retained as non-personal reference data",
            "Immutable campaign rules support historical reward auditing"),

    CANDIDATE_SUBMISSION_PII(
            "CANDIDATE_SUBMISSION_PII",
            DataSensitivity.RESTRICTED_PII,
            "referral_submissions",
            "candidate_first_name, candidate_last_name, candidate_email, candidate_phone, notes",
            "Candidate referral submission and hiring pipeline tracking",
            "CANDIDATE, REFERRER (status only), COMPANY_ADMIN, SUPER_ADMIN",
            "Configurable policy (default: 180 days after inactivity)",
            "Referential-safe pseudonymization: candidate name masked, email anonymized, phone nullified, notes redacted",
            "Submission ID preserved to maintain relational links to applications and reward references"),

    VERIFICATION_EVIDENCE(
            "VERIFICATION_EVIDENCE",
            DataSensitivity.RESTRICTED_PII,
            "referral_verification_evidences",
            "document_reference, file_name, file_checksum_sha256, review_decision_notes",
            "Pre-hire and employment verification evidence validation",
            "CANDIDATE, VERIFIER, COMPANY_ADMIN, SUPER_ADMIN",
            "Configurable policy (default: 365 days after verification)",
            "Physical file deletion, document_reference and file_name purged to [PURGED], notes redacted, archived",
            "Evidence record ID preserved for auditability while removing sensitive attachments"),

    CANDIDATE_CONSENT_RECORDS(
            "CANDIDATE_CONSENT_RECORDS",
            DataSensitivity.CONFIDENTIAL_PII,
            "referral_candidate_consents, referral_candidate_disclosures",
            "candidate_email, candidate_phone, consent_purpose, capture_method, ip_address",
            "Proof of candidate consent for referral representation and outreach",
            "CANDIDATE, COMPLIANCE_OFFICER, SUPER_ADMIN",
            "Retained as compliance evidence for regulatory audit window",
            "Consent status transitioned to WITHDRAWN, IP address and user-agent redacted",
            "Consent capture audit trail required for GDPR/CCPA dispute defense"),

    NOTIFICATION_DELIVERY_LOGS(
            "NOTIFICATION_DELIVERY_LOGS",
            DataSensitivity.INTERNAL,
            "referral_notification_logs",
            "recipient_email, in_app_notification_id, email_message_id, email_status, last_error",
            "Operational audit of referral notification and email delivery channels",
            "RECIPIENT_USER, SUPER_ADMIN",
            "Configurable policy (default: 90 days)",
            "Recipient email sanitized to anonymized address; technical delivery IDs preserved",
            "Provides delivery proof without indefinitely retaining cleartext email addresses"),

    FINANCIAL_LEDGER_TRANSACTIONS(
            "FINANCIAL_LEDGER_TRANSACTIONS",
            DataSensitivity.CONFIDENTIAL,
            "hirr_credit_ledger_transactions, referral_credit_awards",
            "transaction_reference, credit_quantity, owner_user_id, balance_after, credit_award_reference",
            "Double-entry bookkeeping, wallet positions, and financial compliance",
            "WALLET_OWNER, FINANCE_ADMIN, AUDITOR, SUPER_ADMIN",
            "Permanent retention mandated by accounting and anti-fraud regulations",
            "IMMUTABLE: Transactions, credit amounts, and ledger references are NEVER deleted. On account erasure, user identity is pseudonymized",
            "Ledger immutability invariant: Balance proofs and historical journals must never be altered or purged");

    private final String categoryCode;
    private final DataSensitivity sensitivity;
    private final String storageLocation;
    private final String fieldsDescription;
    private final String purposeOfProcessing;
    private final String authorizedRoles;
    private final String retentionPolicyDefault;
    private final String deletionBehavior;
    private final String financialAuditConstraints;

    public static List<ReferralDataClassification> getAllCategories() {
        return Arrays.asList(values());
    }
}

