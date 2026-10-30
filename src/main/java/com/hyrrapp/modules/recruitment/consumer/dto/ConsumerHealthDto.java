package com.hyrrapp.modules.recruitment.consumer.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Health and operational telemetry summary for the Recruitment Consumer Inbox (Module 30).
 */
@Data
@Builder
public class ConsumerHealthDto {
    private String status;
    private long totalRecords;
    private long processedCount;
    private long retryPendingCount;
    private long quarantinedCount;
    private long deadLetterCount;
    private long activeLeaseCount;
    private Map<String, Long> statusBreakdown;
    private LocalDateTime timestamp;
}

