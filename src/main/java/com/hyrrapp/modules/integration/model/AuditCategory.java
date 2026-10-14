package com.hyrrapp.modules.integration.model;

/**
 * Architectural domain categories for integration audit findings.
 */
public enum AuditCategory {
    AUTHENTICATION_SECURITY("Authentication & Identity Federation"),
    TENANT_ISOLATION("Multi-Tenancy & Tenant Isolation"),
    CREDENTIAL_VAULT("Credential Security & Secret Management"),
    PROVIDER_ABSTRACTION("Provider Abstraction & Lifecycle Engine"),
    WEBHOOKS_EVENTS("Webhooks & Asynchronous Event Processing"),
    OBSERVABILITY_AUDIT("Audit Logging, Telemetry & Observability"),
    PERFORMANCE_RESILIENCE("Resilience, Rate Limiting & Circuit Breakers"),
    COMPLIANCE_GOVERNANCE("Enterprise Governance & Access Policies");

    private final String displayName;

    AuditCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
