package com.hyrrapp.common.versioning;

/**
 * Standard API lifecycle states following HirrApp API Governance policy (Module 52).
 */
public enum ApiLifecycleState {
    /**
     * Contract is under development or experimental validation; not yet approved for production traffic.
     */
    DRAFT,

    /**
     * Active production release; fully supported and recommended for all new clients.
     */
    ACTIVE,

    /**
     * Still available and fully functional, but a successor version exists; migration is expected.
     */
    DEPRECATED,

    /**
     * Deprecated with an approved, binding sunset date announced to consumers.
     */
    SUNSET_SCHEDULED,

    /**
     * Decommissioned endpoint; no longer accepts normal requests and returns HTTP 410 Gone.
     */
    RETIRED,

    /**
     * Endpoint disabled immediately due to a severe security vulnerability or operational incident.
     */
    EMERGENCY_DISABLED
}
