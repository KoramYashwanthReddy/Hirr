package com.hyrrapp.modules.persistence.migration;

import com.hyrrapp.modules.persistence.ownership.DatabaseDomain;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Strategy manager for PostgreSQL multi-schema database-per-service isolation (Module 13).
 * Generates and validates non-destructive schema separation statements.
 */
@Component
@Slf4j
public class SchemaIsolationStrategy {

    /**
     * Generates idempotent schema creation DDL for all canonical database domains.
     */
    public List<String> generateSchemaCreationDdl() {
        return Arrays.stream(DatabaseDomain.values())
                .map(domain -> String.format("CREATE SCHEMA IF NOT EXISTS %s;", domain.getTargetSchema()))
                .toList();
    }

    /**
     * Generates a non-destructive schema migration query moving an owned table into its target schema.
     */
    public String generateTableMoveDdl(String currentSchema, String targetSchema, String tableName) {
        return String.format("ALTER TABLE IF EXISTS %s.%s SET SCHEMA %s;", currentSchema, tableName, targetSchema);
    }
}
