package com.hyrrapp.modules.support.ticket.service;

import com.hyrrapp.modules.support.ticket.dto.*;

import java.util.List;

public interface SupportTicketService {

    TicketSummaryDto getSummary();

    TicketDto createTicket(CreateTicketRequest request, Long requesterUserId, String requesterEmail, String requesterName, String clientIp);

    TicketDto getTicketByReference(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent, String clientIp);

    java.util.Optional<TicketDto> findTicketByReference(String publicReference);

    List<TicketDto> getAllTickets();

    TicketPageResponse<TicketDto> getRequesterTickets(Long requesterUserId, int page, int size, String status);

    TicketPageResponse<TicketDto> getAgentTickets(Long agentUserId, String agentCompanyScope, int page, int size, String status, String companyId);

    List<TicketAuditLogDto> getAudits(String publicReference, Long actorUserId);

    TicketDto updateTicketClassification(String publicReference, com.hyrrapp.modules.support.ticket.priority.dto.UpdateTicketClassificationRequest request, Long callerUserId, String callerEmail, boolean isSupportAgent, String clientIp);

    com.hyrrapp.modules.support.ticket.lifecycle.dto.AvailableTransitionsResponse getAvailableTransitions(String publicReference, Long callerUserId, boolean isSupportAgent);

    com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionResultDto transitionTicketStatus(String publicReference, com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest request, Long callerUserId, String callerEmail, boolean isSupportAgent, String clientIp);

    String generateUniqueReference();
}

