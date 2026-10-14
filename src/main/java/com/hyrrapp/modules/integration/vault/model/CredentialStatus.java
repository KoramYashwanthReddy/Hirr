package com.hyrrapp.modules.integration.vault.model;

/**
 * Lifecycle state of a stored integration credential.
 */
public enum CredentialStatus {
    ACTIVE("Credential is active and valid for provider execution"),
    EXPIRED("Credential or token has expired and requires refresh or replacement"),
    REVOKED("Credential has been revoked remotely or locally"),
    INVALID("External provider rejected this credential as invalid"),
    ROTATION_REQUIRED("Security policy mandates rotation of this credential");

    private final String description;

    CredentialStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
