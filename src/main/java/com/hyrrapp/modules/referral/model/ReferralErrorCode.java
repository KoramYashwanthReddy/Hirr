package com.hyrrapp.modules.referral.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * Standardized, machine-readable error codes for the HirrApp Enterprise Referral Subsystem (Module 04).
 * Provides canonical HTTP status mappings, category classifications, and operational remediation guidance.
 */
@Getter
@RequiredArgsConstructor
public enum ReferralErrorCode {

    REFERRAL_VALIDATION_FAILED(
            HttpStatus.BAD_REQUEST,
            "VALIDATION",
            "Validation failed for referral request payload.",
            "Verify all required fields, formatting constraints, email structure, and numeric boundaries."
    ),

    REFERRAL_POLICY_VIOLATION(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "POLICY",
            "Referral operation violates tenant referral policy rules.",
            "Review company referral policy configuration, cooling-off rules, or probation restrictions."
    ),

    SELF_REFERRAL_PROHIBITED(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "ELIGIBILITY",
            "Referrer and candidate cannot be the same individual (REF-DOM-010).",
            "Users may not refer themselves for open roles. Provide a distinct candidate identity."
    ),

    DUPLICATE_CANDIDATE_REFERRAL(
            HttpStatus.CONFLICT,
            "CONFLICT",
            "Candidate has already been submitted for this company and position (REF-DOM-011).",
            "Submissions are deduplicated per candidate email and job vacancy. Check existing candidate record."
    ),

    CANDIDATE_RECENTLY_REFERRED(
            HttpStatus.CONFLICT,
            "CONFLICT",
            "Candidate is currently within an active referral cooling-off period (REF-DOM-012).",
            "Wait until the company policy cooling-off window (e.g. 180 days) has elapsed."
    ),

    INACTIVE_CAMPAIGN(
            HttpStatus.BAD_REQUEST,
            "CAMPAIGN",
            "Referral campaign is inactive, draft, or expired (REF-DOM-004).",
            "Activate the campaign or verify that current date falls within campaign start and end dates."
    ),

    CAMPAIGN_BUDGET_EXHAUSTED(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "FINANCIAL",
            "Referral campaign bounty budget has reached its allocated ceiling.",
            "Increase campaign bounty budget or allocate additional reward reserve."
    ),

    INELIGIBLE_REFERRER(
            HttpStatus.FORBIDDEN,
            "ELIGIBILITY",
            "User is ineligible to participate in this referral program (REF-DOM-009).",
            "Check user role, company membership status, or employee probation period."
    ),

    REFERRAL_LINK_EXPIRED(
            HttpStatus.GONE,
            "ATTRIBUTION",
            "Referral tracking link has expired or reached click limits.",
            "Generate a new referral link token or renew the existing campaign link."
    ),

    REFERRAL_RESOURCE_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "RESOURCE",
            "Requested referral entity or record does not exist.",
            "Verify the requested referral identifier, token, or entity key."
    ),

    REFERRAL_TENANT_ACCESS_DENIED(
            HttpStatus.FORBIDDEN,
            "SECURITY",
            "Access to referral data for the requested company tenant is forbidden.",
            "Ensure the active user session holds valid membership within the target company organization."
    ),

    REWARD_ELIGIBILITY_NOT_MET(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "FINANCIAL",
            "Candidate hiring milestones and probation requirements have not been met (REF-DOM-014).",
            "Milestone verification and probation completion are required before bounty qualification."
    ),

    INVALID_STATUS_TRANSITION(
            HttpStatus.CONFLICT,
            "LIFECYCLE",
            "Requested state transition is invalid for current referral lifecycle state.",
            "Refer to the referral submission and reward lifecycle state machine specifications."
    ),

    REFERRAL_RATE_LIMIT_EXCEEDED(
            HttpStatus.TOO_MANY_REQUESTS,
            "RATE_LIMIT",
            "Too many referral requests submitted. Rate limit exceeded.",
            "Wait for the rate limiting window to reset before submitting additional referral requests."
    ),

    RISK_ASSESSMENT_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "RISK",
            "Referral risk assessment record not found.",
            "Verify the assessment reference or referral ID and retry."
    ),

    RISK_RULE_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "RISK",
            "Referral risk rule not found.",
            "Verify the rule ID or rule code in the risk rule catalogue."
    ),

    INVALID_RISK_RULE_CONFIGURATION(
            HttpStatus.BAD_REQUEST,
            "RISK",
            "Invalid risk rule configuration parameters.",
            "Ensure weight is between 1 and 100, severity is valid, and required fields are supplied."
    ),

    IDENTITY_EVALUATION_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "IDENTITY",
            "Referral identity evaluation record not found.",
            "Verify the referral identifier or evaluation reference and retry."
    ),

    IDENTITY_EVALUATION_FAILED(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "IDENTITY",
            "Referral identity evaluation failed due to invalid participant state or unavailable identity records.",
            "Inspect the referral participants and ensure valid user or submission data is available."
    ),

    INTERNAL_REFERRAL_ERROR(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "SYSTEM",
            "An unexpected internal error occurred in the referral subsystem.",
            "Contact HirrApp enterprise support with the associated correlation ID."
    );

    private final HttpStatus httpStatus;
    private final String category;
    private final String defaultMessage;
    private final String remediationAdvice;
}

