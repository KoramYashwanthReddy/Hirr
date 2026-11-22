package com.hyrrapp.modules.support.ticket.service;

import com.hyrrapp.modules.support.ticket.dto.*;

import java.time.Instant;
import java.util.List;

public interface SupportTicketService {

    TicketSummaryDto getSummary();

    TicketDto createTicket(CreateTicketRequest request, Long requesterUserId, String requesterEmail, String requesterName, String clientIp);

    TicketDto getTicketByReference(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent, String clientIp);

    java.util.Optional<TicketDto> findTicketByReference(String publicReference);

    List<TicketDto> getAllTickets();

    TicketPageResponse<TicketDto> getRequesterTickets(Long requesterUserId, int page, int size, String status);

    RequesterTicketMetrics getRequesterTicketMetrics(Long requesterUserId, String companyId);

    List<String> getRequesterCompanyIds(Long requesterUserId);

    TicketPageResponse<TicketDto> searchRequesterTickets(Long requesterUserId, String companyId, String status,
                                                         String category, String priority, Instant dateFrom,
                                                         Instant dateTo, String query, String sortField,
                                                         boolean ascending, int page, int size);

    TicketPageResponse<TicketDto> getAgentTickets(Long agentUserId, String agentCompanyScope, int page, int size, String status, String companyId);

    List<TicketAuditLogDto> getAudits(String publicReference, Long actorUserId);

    List<TicketAuditLogDto> getAudits(String publicReference, Long actorUserId, String tenantScope);

    TicketPageResponse<TicketAuditLogDto> getAuditsPage(String publicReference, Long actorUserId, String tenantScope,
                                                        int page, int size);

    TicketDto updateTicketClassification(String publicReference, com.hyrrapp.modules.support.ticket.priority.dto.UpdateTicketClassificationRequest request, Long callerUserId, String callerEmail, boolean isSupportAgent, String clientIp);

    com.hyrrapp.modules.support.ticket.lifecycle.dto.AvailableTransitionsResponse getAvailableTransitions(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent);

    com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionResultDto transitionTicketStatus(String publicReference, com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest request, Long callerUserId, String callerEmail, boolean isSupportAgent, String clientIp);

    String generateUniqueReference();
}

