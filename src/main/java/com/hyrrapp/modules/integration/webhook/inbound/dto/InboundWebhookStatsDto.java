package com.hyrrapp.modules.integration.webhook.inbound.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundWebhookStatsDto {
    private long totalEventsReceived;
    private long totalProcessed;
    private long totalDuplicate;
    private long totalRejected;
    private long totalFailed;
    private Map<String, Long> eventsByProvider;
    private LocalDateTime generatedAt;
}
