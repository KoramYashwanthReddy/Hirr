package com.hyrrapp.search.slo;

/**
 * Lifecycle states of an operational search incident in HUSP (Module 55).
 */
public enum SearchIncidentState {
    DETECTED,
    ACKNOWLEDGED,
    INVESTIGATING,
    MITIGATING,
    RESOLVED,
    POST_MORTEM_REQUIRED,
    CLOSED
}

