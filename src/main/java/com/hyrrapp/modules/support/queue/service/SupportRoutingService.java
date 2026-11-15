package com.hyrrapp.modules.support.queue.service;

import com.hyrrapp.modules.support.queue.dto.CreateRoutingRuleRequest;
import com.hyrrapp.modules.support.queue.dto.ManualRerouteRequest;
import com.hyrrapp.modules.support.queue.dto.RoutingDecisionDto;
import com.hyrrapp.modules.support.queue.dto.RoutingRuleDto;
import com.hyrrapp.modules.support.queue.dto.UpdateRoutingRuleRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;

import java.util.List;
import java.util.Optional;

public interface SupportRoutingService {

    List<RoutingRuleDto> getAllRules(String companyId, Boolean enabledOnly);

    Optional<RoutingRuleDto> getRuleById(String ruleId);

    RoutingRuleDto createRule(CreateRoutingRuleRequest request, Long actorUserId);

    RoutingRuleDto updateRule(String ruleId, UpdateRoutingRuleRequest request, Long actorUserId);

    void deleteOrDisableRule(String ruleId, Long actorUserId);

    RoutingDecisionDto evaluateAndRouteTicket(TicketDto ticket, boolean isManual, String manualReason, Long actorUserId, String actorEmail);

    RoutingDecisionDto manualRerouteTicket(String ticketReference, ManualRerouteRequest request, Long actorUserId, String actorEmail);

    List<RoutingDecisionDto> getTicketRoutingHistory(String ticketReference);
}

