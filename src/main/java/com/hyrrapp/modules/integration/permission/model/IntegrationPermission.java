package com.hyrrapp.modules.integration.permission.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.hyrrapp.modules.integration.model.IntegrationCapability;

/**
 * Canonical permission keys for Module 12 Role-Based Integration Permissions.
 * Bridges granular operations to security permissions and underlying IntegrationCapabilities.
 */
public enum IntegrationPermission {
    // Catalog & Discovery
    INTEGRATION_CATALOG_READ("Read available integration providers in catalog", IntegrationCapability.VIEW_CATALOG, false),
    INTEGRATION_CATALOG_MANAGE("Create, update, or deprecate provider definitions in catalog", IntegrationCapability.MANAGE_CATALOG, true),

    // Instances & Lifecycle
    INTEGRATION_INSTANCE_READ("View technical configuration, health, and status of integration instances", IntegrationCapability.VIEW_DETAILS, false),
    INTEGRATION_INSTANCE_CREATE("Add and register new integration instances", IntegrationCapability.ADD_INTEGRATION, false),
    INTEGRATION_INSTANCE_UPDATE("Configure integration connection parameters and metadata", IntegrationCapability.CONFIGURE_INTEGRATION, false),
    INTEGRATION_INSTANCE_DELETE("Decommission or delete integration instances", IntegrationCapability.DISCONNECT, false),

    // Account Connections & Testing
    INTEGRATION_AUTH_INITIATE("Initiate OAuth consent flow or external account authorization", IntegrationCapability.INITIATE_AUTH, false),
    INTEGRATION_CONNECT("Initiate OAuth consent flow and link external accounts", IntegrationCapability.CONNECT_ACCOUNT, false),
    INTEGRATION_DISCONNECT("Disconnect external accounts and revoke remote tokens", IntegrationCapability.DISCONNECT, false),
    INTEGRATION_TEST("Execute connection and credential diagnostic checks", IntegrationCapability.TEST_CONNECTION, false),
    INTEGRATION_TOGGLE_STATUS("Enable or disable active integration instance status", IntegrationCapability.TOGGLE_STATUS, false),

    // Credentials & Keys
    INTEGRATION_CREDENTIAL_READ("View sanitized credential and account metadata", IntegrationCapability.VIEW_DETAILS, false),
    INTEGRATION_CREDENTIAL_MANAGE("Store, rotate, re-encrypt, or revoke integration credentials", IntegrationCapability.MANAGE_CREDENTIALS, false),
    INTEGRATION_API_KEY_READ("View metadata for issued platform or company API keys", IntegrationCapability.VIEW_DETAILS, false),
    INTEGRATION_API_KEY_MANAGE("Create, rotate, or revoke platform/company API keys", IntegrationCapability.MANAGE_CREDENTIALS, false),

    // Governance & Ownership
    INTEGRATION_OWNERSHIP_READ("Inspect detailed ownership boundaries and tenant relationships", IntegrationCapability.VIEW_OWNERSHIP_METADATA, false),
    INTEGRATION_OWNERSHIP_TRANSFER("Transfer integration instance ownership across tenants", IntegrationCapability.TRANSFER_OWNERSHIP, false),
    INTEGRATION_POLICY_MANAGE("Configure company or platform-level governance policies", IntegrationCapability.MANAGE_POLICIES, false),
    INTEGRATION_COMPANY_SETTINGS_MANAGE("Configure company-wide integration policy defaults and settings", IntegrationCapability.MANAGE_COMPANY_SETTINGS, false),
    INTEGRATION_PERMISSION_READ("View role-to-permission mappings and effective capabilities", IntegrationCapability.VIEW_DETAILS, false),
    INTEGRATION_PERMISSION_MANAGE("Configure custom company role-to-permission assignments", IntegrationCapability.MANAGE_POLICIES, false),

    // Webhooks & Events
    INTEGRATION_WEBHOOK_READ("Inspect registered webhooks and delivery status", IntegrationCapability.VIEW_DETAILS, false),
    INTEGRATION_WEBHOOK_MANAGE("Register, configure, and inspect inbound/outbound webhooks", IntegrationCapability.MANAGE_WEBHOOKS, false),

    // Observability & Audit
    INTEGRATION_LOG_READ("Inspect integration execution logs and error details", IntegrationCapability.VIEW_LOGS, false),
    INTEGRATION_METRICS_READ("Inspect operational throughput and latency metrics", IntegrationCapability.VIEW_METRICS, false),
    INTEGRATION_AUDIT_READ("Review immutable audit trail of integration state changes", IntegrationCapability.VIEW_AUDIT_EVENTS, false),

    // Platform-Level Admin
    INTEGRATION_PLATFORM_ADMIN("Execute platform-wide integration operations across all tenants", IntegrationCapability.MANAGE_PLATFORM_SETTINGS, true);

    private final String description;
    private final IntegrationCapability underlyingCapability;
    private final boolean platformRestricted;

    IntegrationPermission(String description, IntegrationCapability underlyingCapability, boolean platformRestricted) {
        this.description = description;
        this.underlyingCapability = underlyingCapability;
        this.platformRestricted = platformRestricted;
    }

    public String getDescription() {
        return description;
    }

    public IntegrationCapability getUnderlyingCapability() {
        return underlyingCapability;
    }

    public boolean isPlatformRestricted() {
        return platformRestricted;
    }

    @JsonCreator
    public static IntegrationPermission fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (IntegrationPermission perm : values()) {
            if (perm.name().equalsIgnoreCase(value.trim())) {
                return perm;
            }
        }
        throw new IllegalArgumentException("Unknown integration permission: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
