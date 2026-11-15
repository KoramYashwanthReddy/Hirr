package com.hyrrapp.modules.support.assignment.service;

import com.hyrrapp.modules.support.assignment.dto.*;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;

import java.util.List;

public interface SupportAssignmentService {

    CurrentAssignmentDto getCurrentAssignment(String ticketReference);

    CurrentAssignmentDto assignTicket(String ticketReference, AssignTicketRequest request, Long actorUserId, String actorEmail);

    CurrentAssignmentDto unassignTicket(String ticketReference, UnassignTicketRequest request, Long actorUserId, String actorEmail);

    CurrentAssignmentDto transferTicket(String ticketReference, TransferTicketRequest request, Long actorUserId, String actorEmail);

    List<TicketOwnershipRecordDto> getOwnershipHistory(String ticketReference);

    List<EligibleAgentDto> getEligibleAgents(String queueId, String companyScope);
}

