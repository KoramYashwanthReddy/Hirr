package com.hyrrapp.common.event.catalog;

/**
 * Lifecycle status of a Domain Event Contract (Module 22).
 *
 * Distinguishes implemented contracts with active runtime endpoints from
 * planned, deprecated, or retired contracts.
 */
public enum EventContractStatus {
    /** Actively published by a verified producer in the current codebase */
    IMPLEMENTED_PUBLISHED,

    /** Implemented locally but not yet published to a broker */
    IMPLEMENTED_UNPUBLISHED,

    /** Actively consumed by a verified listener/consumer in the current codebase */
    IMPLEMENTED_CONSUMED,

    /** Consumed by handlers but producer is external or upstream */
    CONSUMED_ONLY,

    /** Both published and consumed by verified services in the current codebase */
    IMPLEMENTED_FULL,

    /** Formally approved in contract registry (Module 03) but implementation scheduled in upcoming phase */
    PLANNED,

    /** Superseded by a newer schema version; supported for backward compatibility during rolling migrations */
    DEPRECATED,

    /** Fully decommissioned; rejected if published */
    RETIRED
}
