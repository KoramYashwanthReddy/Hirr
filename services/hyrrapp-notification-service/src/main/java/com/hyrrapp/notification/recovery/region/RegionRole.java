package com.hyrrapp.notification.recovery.region;

/**
 * Module 48: Regional Role within HirrApp Disaster Recovery & Failover Topology.
 */
public enum RegionRole {
    /**
     * Primary authoritative region with read/write database authority and active event consumers.
     */
    PRIMARY,

    /**
     * Secondary warm standby region. Replicating database, passive consumers, dispatch gated.
     */
    STANDBY,

    /**
     * Active transition in progress: promoting standby to primary writer.
     */
    FAILOVER_IN_PROGRESS,

    /**
     * Controlled transition in progress: synchronizing and returning writer authority to primary.
     */
    FAILBACK_IN_PROGRESS,

    /**
     * Fenced / isolated region whose writer authority has been forcibly revoked to prevent split-brain.
     */
    FENCED;

    public boolean isAuthoritativeWriter() {
        return this == PRIMARY;
    }

    public boolean isDispatchAllowed() {
        return this == PRIMARY;
    }
}

