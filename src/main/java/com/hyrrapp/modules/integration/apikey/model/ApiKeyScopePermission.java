package com.hyrrapp.modules.integration.apikey.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Granular least-privilege permission scopes for Platform API Keys.
 */
public enum ApiKeyScopePermission {
    READ_JOBS("Read job postings and vacancies", false),
    WRITE_JOBS("Create and modify job postings", false),
    READ_APPLICATIONS("Read candidate applications and resumes", false),
    WRITE_APPLICATIONS("Submit or update job applications", false),
    READ_COMPANY("Read company profiles and membership", false),
    WRITE_COMPANY("Update company settings and profile", false),
    MANAGE_INTEGRATIONS("Manage integration instances and connectors", false),
    READ_ANALYTICS("Read hiring and integration performance metrics", false),
    PLATFORM_ADMIN("Execute platform-level administrative operations", true);

    private final String description;
    private final boolean platformRestricted;

    ApiKeyScopePermission(String description, boolean platformRestricted) {
        this.description = description;
        this.platformRestricted = platformRestricted;
    }

    public String getDescription() {
        return description;
    }

    public boolean isPlatformRestricted() {
        return platformRestricted;
    }

    @JsonCreator
    public static ApiKeyScopePermission fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (ApiKeyScopePermission perm : values()) {
            if (perm.name().equalsIgnoreCase(value.trim())) {
                return perm;
            }
        }
        throw new IllegalArgumentException("Unknown API key permission scope: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
