package com.hyrrapp.modules.support.analytics.performance.dto;

import com.hyrrapp.modules.support.analytics.dto.TicketReportItemDto;
import com.hyrrapp.modules.support.analytics.dto.TicketVolumeTrendDto;
import com.hyrrapp.modules.support.assignment.dto.TicketOwnershipRecordDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentDetailPerformanceDto {
    private AgentPerformanceDto summary;
    private List<TicketReportItemDto> recentAssignedTickets;
    private List<TicketReportItemDto> recentResolutions;
    private List<TicketOwnershipRecordDto> ownershipHistory;
    private List<TicketVolumeTrendDto.VolumeDataPointDto> resolutionTrend;
}

