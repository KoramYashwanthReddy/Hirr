package com.hyrrapp.search.readiness;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The 20 canonical production readiness gates evaluated for HUSP enterprise certification.
 */
@Getter
@RequiredArgsConstructor
public enum ProductionReadinessGate {
    G_01("G-01", "Architecture verified"),
    G_02("G-02", "Core search functionality accepted"),
    G_03("G-03", "Indexing and synchronization verified"),
    G_04("G-04", "Search data consistency verified"),
    G_05("G-05", "Authentication and authorization verified"),
    G_06("G-06", "Tenant isolation verified"),
    G_07("G-07", "Sensitive data protection verified"),
    G_08("G-08", "Search relevance evaluated"),
    G_09("G-09", "Frontend functionality accepted"),
    G_10("G-10", "API and event contracts verified"),
    G_11("G-11", "Performance evidence available"),
    G_12("G-12", "Reliability and failure handling verified"),
    G_13("G-13", "Monitoring and alerting reviewed"),
    G_14("G-14", "Backup and recovery reviewed"),
    G_15("G-15", "Deployment and rollback reviewed"),
    G_16("G-16", "Configuration governance verified"),
    G_17("G-17", "Documentation and runbooks accepted"),
    G_18("G-18", "Critical defects resolved"),
    G_19("G-19", "Regression tests passed"),
    G_20("G-20", "Operational ownership documented");

    private final String code;
    private final String requirement;
}

