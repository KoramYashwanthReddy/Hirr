package com.hyrrapp.modules.integration.oauth.model;

/**
 * Audit outcome of remote provider OAuth token revocation.
 */
public enum RemoteRevocationStatus {
    NOT_SUPPORTED,
    PENDING,
    CONFIRMED,
    FAILED
}
