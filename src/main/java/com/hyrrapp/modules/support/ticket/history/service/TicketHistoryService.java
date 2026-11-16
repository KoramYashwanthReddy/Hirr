package com.hyrrapp.modules.support.ticket.history.service;

import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.CreateResolutionRecordRequest;
import com.hyrrapp.modules.support.ticket.history.dto.HistorySummaryDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketResolutionRecordDto;

import java.util.List;
import java.util.Optional;

public interface TicketHistoryService {

    HistorySummaryDto getSummary();

    TicketHistoryRecordDto recordActivity(TicketHistoryRecordDto record);

    TicketPageResponse<TicketHistoryRecordDto> getTicketHistory(
            String publicReference,
            int page,
            int size,
            String activityType,
            Long callerUserId,
            String callerEmail,
            boolean isSupportAgent);

    TicketResolutionRecordDto createOrUpdateResolution(
            String publicReference,
            CreateResolutionRecordRequest request,
            Long callerUserId,
            String callerEmail,
            String callerName,
            boolean isSupportAgent,
            String clientIp);

    Optional<TicketResolutionRecordDto> getLatestResolution(
            String publicReference,
            Long callerUserId,
            boolean isSupportAgent);

    default Optional<TicketResolutionRecordDto> getLatestResolution(
            String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent) {
        return getLatestResolution(publicReference, callerUserId, isSupportAgent);
    }

    List<TicketResolutionRecordDto> getResolutionHistory(
            String publicReference,
            Long callerUserId,
            boolean isSupportAgent);

    default List<TicketResolutionRecordDto> getResolutionHistory(
            String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent) {
        return getResolutionHistory(publicReference, callerUserId, isSupportAgent);
    }

    void recordTicketCreated(TicketDto ticket, Long actorUserId, String actorEmail, String actorName, String actorType);

    void recordFieldChange(Long ticketId, String publicReference, String activityType, String summary,
                           String fieldName, String previousValue, String newValue, String reason,
                           String visibility, Long actorUserId, String actorEmail, String actorName, String actorType);

    void recordStatusTransition(Long ticketId, String publicReference, String previousStatus, String nextStatus,
                                String reason, String resolutionSummary, Long actorUserId, String actorEmail,
                                String actorName, String actorType);
}

