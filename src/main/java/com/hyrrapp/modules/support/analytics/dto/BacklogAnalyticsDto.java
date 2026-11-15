package com.hyrrapp.modules.support.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BacklogAnalyticsDto {
    private long currentBacklogCount;
    private Map<String, Long> backlogByStatus;
    private Map<String, Long> backlogByPriority;
    private Map<String, Long> backlogByCategory;
    private Map<String, Long> backlogByChannel;
    private Map<String, Long> agingBuckets; // LESS_THAN_24H, ONE_TO_TWO_DAYS, THREE_TO_SEVEN_DAYS, MORE_THAN_SEVEN_DAYS
    private List<TicketReportItemDto> oldestOpenTickets;
}

