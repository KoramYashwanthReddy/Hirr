package com.hyrrapp.modules.support.analytics.bi.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BiBacklogAgingDto {
    private long totalUnresolvedBacklog;
    private long openCount;
    private long inProgressCount;
    private long pendingCount;
    private long waitingOnCustomerCount;
    private long unassignedCount;

    // 5 Canonical Age Buckets (INV-ABI-05)
    private long under4HoursCount;
    private long hours4To24Count;
    private long days1To3Count;
    private long days4To7Count;
    private long over7DaysCount;

    private Map<String, Long> backlogByPriority;
    private Map<String, Long> backlogByQueue;
    private Map<String, Long> backlogByCategory;
}

