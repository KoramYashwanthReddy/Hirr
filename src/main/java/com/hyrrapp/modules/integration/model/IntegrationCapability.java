package com.hyrrapp.modules.integration.model;

/**
 * Granular capabilities for role-based integration access control across scopes.
 */
public enum IntegrationCapability {
    VIEW_CATALOG("View available integrations in catalog"),
    VIEW_DETAILS("View technical configuration details and health of integrations"),
    ADD_INTEGRATION("Add and register a new integration instance"),
    INITIATE_AUTH("Initiate OAuth 2.0 consent flow or external account authorization"),
    CONNECT_ACCOUNT("Link an external account or provider"),
    CONFIGURE_INTEGRATION("Modify integration connection parameters"),
    TEST_CONNECTION("Execute connectivity and credential validation checks"),
    TOGGLE_STATUS("Enable or disable active integration state"),
    DISCONNECT("Disconnect external provider and revoke authorization"),
    VIEW_LOGS("Inspect integration execution logs and error details"),
    VIEW_METRICS("Inspect operational throughput and latency metrics"),
    MANAGE_COMPANY_SETTINGS("Configure company-wide integration policy defaults"),
    MANAGE_PLATFORM_SETTINGS("Configure global platform integration endpoints"),
    MANAGE_CREDENTIALS("Store, rotate, or delete integration secrets and keys"),
    MANAGE_WEBHOOKS("Register, configure, and inspect inbound/outbound webhooks"),
    VIEW_AUDIT_EVENTS("Review immutable audit trail of integration state changes"),
    MANAGE_POLICIES("Configure company or platform-level integration governance rules"),
    TRANSFER_OWNERSHIP("Transfer integration instance ownership within authorized tenant boundaries"),
    VIEW_OWNERSHIP_METADATA("Inspect detailed ownership boundaries and tenant relationships"),
    MANAGE_CATALOG("Create, update, activate, deprecate, or disable global provider definitions in catalog");

    private final String description;

    IntegrationCapability(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
