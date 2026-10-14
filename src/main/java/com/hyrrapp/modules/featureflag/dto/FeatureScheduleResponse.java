package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.ScheduleOperationType;
import com.hyrrapp.modules.featureflag.entity.ScheduleStatus;
import lombok.*;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureScheduleResponse {

    private Long id;
    private String name;
    private String description;
    private ScheduleOperationType operationType;
    private Long featureFlagId;
    private String featureFlagKey;
    private String featureFlagName;
    private Long environmentId;
    private String environmentKey;
    private String environmentName;
    private Long rolloutId;
    private String rolloutName;
    private Map<String, Object> payload;
    private Instant scheduledTime;
    private String scheduledTimeFormatted;
    private String requestedTimezone;
    private ScheduleStatus status;
    private int attemptCount;
    private int maxRetries;
    private Instant lastAttemptAt;
    private Instant executedAt;
    private Instant nextRetryAt;
    private String lastErrorCode;
    private String failureReason;
    private Long version;
    private String createdBy;
    private String updatedBy;
    private Instant createdAt;
    private Instant updatedAt;
    private boolean retryable;
    private boolean cancellable;
    private boolean editable;
}
