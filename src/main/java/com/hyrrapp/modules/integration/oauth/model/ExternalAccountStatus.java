package com.hyrrapp.modules.integration.oauth.model;

/**
 * Connection and authorization status of a linked third-party external account.
 */
public enum ExternalAccountStatus {
    CONNECTED,
    REAUTHORIZATION_REQUIRED,
    DISCONNECTED,
    REVOKED
}
