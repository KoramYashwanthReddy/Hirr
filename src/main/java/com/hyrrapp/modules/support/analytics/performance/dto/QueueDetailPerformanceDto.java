package com.hyrrapp.modules.support.analytics.performance.dto;

import com.hyrrapp.modules.support.analytics.dto.TicketReportItemDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QueueDetailPerformanceDto {
    private QueuePerformanceDto summary;
    private List<TicketReportItemDto> unassignedTickets;
    private List<TicketReportItemDto> recentActivity;
}

