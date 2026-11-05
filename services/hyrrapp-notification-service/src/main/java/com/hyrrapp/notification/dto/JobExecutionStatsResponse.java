package com.hyrrapp.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Module 24: Aggregate statistics for background scheduler health and queue depths.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobExecutionStatsResponse {

    private long scheduled;
    private long running;
    private long retryWait;
    private long completed;
    private long failed;
    private long cancelled;
    private long expired;
    private long staleRecovered;
    private long escalated;
    private long total;
}

