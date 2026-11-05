package com.hyrrapp.notification.entity;

import java.util.Locale;

/**
 * Module 17: Canonical Recipient Categories for Notification Eligibility Rules.
 */
public enum RecipientCategory {
    ANY,
    END_USER,
    CANDIDATE,
    RECRUITER,
    HIRING_MANAGER,
    COMPANY_ADMIN,
    VERIFICATION_REVIEWER,
    SUPER_ADMIN;

    public static RecipientCategory fromRole(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return END_USER;
        }
        String normalized = rawRole.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("ROLE_")) {
            normalized = normalized.substring(5);
        }
        return switch (normalized) {
            case "CANDIDATE", "JOB_SEEKER" -> CANDIDATE;
            case "RECRUITER", "TALENT_ACQUISITION" -> RECRUITER;
            case "HIRING_MANAGER", "INTERVIEWER" -> HIRING_MANAGER;
            case "COMPANY_ADMIN", "EMPLOYER_ADMIN", "ORG_ADMIN" -> COMPANY_ADMIN;
            case "VERIFICATION_REVIEWER", "COMPLIANCE_OFFICER", "TRUST_REVIEWER" -> VERIFICATION_REVIEWER;
            case "SUPER_ADMIN", "SUPERADMIN", "ADMIN" -> SUPER_ADMIN;
            case "ANY" -> ANY;
            default -> END_USER;
        };
    }
}

