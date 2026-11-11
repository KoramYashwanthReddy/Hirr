package com.hyrrapp.modules.referral.workers.model;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Immutable token and claim lease handle held by a worker instance during task execution (Module 93).
 */
@Value
@Builder
public class WorkerClaim {
    Long leaseId;
    String taskKey;
    String claimToken;
    Long fencingToken;
    String ownerInstanceId;
    LocalDateTime leaseExpiresAt;
}

