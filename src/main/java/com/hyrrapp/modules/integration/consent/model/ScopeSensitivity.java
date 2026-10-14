package com.hyrrapp.modules.integration.consent.model;

/**
 * Sensitivity classification for requested integration permissions and scopes.
 */
public enum ScopeSensitivity {
    /** Standard non-sensitive operational data (e.g. read basic profile, write chat notice). */
    STANDARD,

    /** Sensitive personal or recruitment data (e.g. read candidate resumes, job applications). */
    SENSITIVE,

    /** Highly restricted or privileged data (e.g. credential vault, write candidate stage, payment billing). */
    RESTRICTED
}
