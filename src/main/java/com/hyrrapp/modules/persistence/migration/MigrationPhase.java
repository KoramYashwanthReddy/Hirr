package com.hyrrapp.modules.persistence.migration;

/**
 * Expand-and-Contract database migration phases (Module 48).
 * Governs backward-compatible schema changes and data migration lifecycle.
 */
public enum MigrationPhase {
    /**
     * Expand Phase: Additive changes only. New columns, tables, and indexes added.
     * Existing running applications remain 100% compatible.
     */
    EXPAND,

    /**
     * Migrate Phase: Dual-write or background batch data transfer.
     * Progressively synchronizes historical data into new structures with checkpoints.
     */
    MIGRATE,

    /**
     * Switch Phase: Reads and writes switched to new structures after readiness checks
     * and data reconciliation pass.
     */
    SWITCH,

    /**
     * Contract Phase: Deprecated columns, tables, and constraints safely removed
     * only after zero active services depend on old structures.
     */
    CONTRACT
}
