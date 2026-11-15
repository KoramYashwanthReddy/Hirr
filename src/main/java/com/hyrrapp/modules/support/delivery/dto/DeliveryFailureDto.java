package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryFailureDto {
    private String eventId;
    private String eventType;
    private String failureCategory;
    private String errorMessage;
    private int attemptCount;
    private String lastAttemptAt;
    private String nextRetryAt;
    private boolean replayable;
}

