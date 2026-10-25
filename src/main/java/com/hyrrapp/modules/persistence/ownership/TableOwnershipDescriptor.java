package com.hyrrapp.modules.persistence.ownership;

import lombok.Builder;
import lombok.Getter;

/**
 * Value object describing canonical database table ownership and migration characteristics (Module 13).
 */
@Getter
@Builder
public class TableOwnershipDescriptor {

    private final String tableName;
    private final String entityClassName;
    private final DatabaseDomain ownerDomain;
    private final String targetSchema;
    private final String primaryKeyColumn;
    private final boolean tenantScoped;
    private final String tenantKeyColumn;
    private final MigrationRisk migrationRisk;
    private final String writeOwnerService;
    private final String crossDomainFkPolicy;

    public enum MigrationRisk {
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }
}
