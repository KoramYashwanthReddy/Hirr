package com.hyrrapp.notification.recovery.region;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegionalStatusDto {

    private String regionId;
    private String peerRegionId;
    private RegionRole regionRole;
    private RegionalDeploymentStrategy deploymentStrategy;
    private boolean writerAuthority;
    private boolean dispatchActive;
    private boolean consumersActive;
    private long replicationLagMs;
    private boolean databaseReachable;
    private boolean redisReachable;
    private Instant lastStatusCheckedAt;
    private Instant lastFailoverTimestamp;
    private String lastFailoverReason;
    private String lastFailoverActor;
}

