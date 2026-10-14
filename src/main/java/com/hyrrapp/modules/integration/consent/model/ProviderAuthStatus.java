package com.hyrrapp.modules.integration.consent.model;

/**
 * Verification state of external provider authorization.
 */
public enum ProviderAuthStatus {
    /** External provider has confirmed active authorization and granted scopes. */
    VERIFIED,

    /** Local consent has been approved; waiting on external OAuth/credential verification. */
    PENDING_VERIFICATION,

    /** Provider does not support remote introspection or authorization verification. */
    UNVERIFIED,

    /** External provider tokens have been revoked remotely. */
    REVOKED_AT_PROVIDER,

    /** Attempt to verify or revoke authorization at the provider failed. */
    FAILED_AT_PROVIDER
}
