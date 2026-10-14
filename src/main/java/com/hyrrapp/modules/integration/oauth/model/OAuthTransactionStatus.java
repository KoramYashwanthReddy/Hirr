package com.hyrrapp.modules.integration.oauth.model;

/**
 * Lifecycle status of an ephemeral OAuth 2.0 authorization transaction.
 */
public enum OAuthTransactionStatus {
    INITIATED,
    EXCHANGED,
    FAILED,
    EXPIRED,
    CANCELLED
}
