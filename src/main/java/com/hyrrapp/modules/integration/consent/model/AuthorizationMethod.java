package com.hyrrapp.modules.integration.consent.model;

/**
 * Protocol or mechanism by which integration authorization is established.
 */
public enum AuthorizationMethod {
    /** OAuth 2.0 Authorization Code flow with Proof Key for Code Exchange (PKCE). */
    OAUTH2_PKCE,

    /** Machine-to-machine API key or shared secret authorization. */
    API_KEY,

    /** Administrative manual grant inside company or platform boundary. */
    MANUAL_ADMIN_GRANT,

    /** Internal system automation provisioning. */
    SYSTEM_PROVISIONED
}
