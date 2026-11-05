package com.hyrrapp.notification.email;

/**
 * Module 18: Explicit machine-readable failure codes for deterministic email template rendering.
 */
public enum EmailRenderErrorCode {
    UNKNOWN_TEMPLATE,
    UNSUPPORTED_VERSION,
    UNSUPPORTED_LOCALE,
    MISSING_REQUIRED_VARIABLE,
    INVALID_VARIABLE_VALUE,
    UNSAFE_URL_REJECTED,
    HEADER_INJECTION_DETECTED,
    UNTRUSTED_MARKUP_REJECTED
}

