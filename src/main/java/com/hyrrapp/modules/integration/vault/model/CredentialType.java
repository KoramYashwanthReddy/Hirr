package com.hyrrapp.modules.integration.vault.model;

/**
 * Supported credential types for integration providers.
 */
public enum CredentialType {
    API_KEY("API Key or Static Bearer Token"),
    BASIC_AUTH("HTTP Basic Authentication Credentials"),
    OAUTH2_TOKENS("OAuth 2.0 Access and Refresh Token Set"),
    WEBHOOK_SECRET("Incoming/Outgoing Webhook Signing Secret"),
    SMTP_CREDENTIALS("SMTP Relay Authentication Credentials"),
    PRIVATE_KEY("Private Key / PEM Certificate");

    private final String description;

    CredentialType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
