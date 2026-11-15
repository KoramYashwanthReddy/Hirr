package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsumerInboxDto {
    private String eventId;
    private String consumerName;
    private String tenantId;
    private String status;
    private int attemptCount;
    private int duplicateCount;
    private String firstReceivedAt;
    private String processedAt;
}

