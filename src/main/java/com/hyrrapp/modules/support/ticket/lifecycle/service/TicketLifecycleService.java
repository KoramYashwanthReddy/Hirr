package com.hyrrapp.modules.support.ticket.lifecycle.service;

import com.hyrrapp.modules.support.ticket.lifecycle.dto.*;

import java.util.List;

public interface TicketLifecycleService {

    LifecycleSummaryDto getSummary();

    List<StatusDefinitionDto> getStatusDefinitions();

    StatusDefinitionDto getStatusDefinition(String code);

    List<AllowedTransitionDto> getAllowedTransitions();

    AllowedTransitionDto getAllowedTransition(String fromStatus, String toStatus);

    List<AllowedTransitionDto> getAvailableTransitionsForStatus(String currentStatus, boolean isSupportAgent, boolean isAdmin);

    void validateTransition(String currentStatus, String targetStatus, boolean isSupportAgent, boolean isAdmin, TicketTransitionRequest request);

    AvailableTransitionsResponse getAvailableTransitions(String publicReference, Long callerUserId, boolean isSupportAgent);

    TicketTransitionResultDto transitionTicket(String publicReference,
                                                TicketTransitionRequest request,
                                                Long callerUserId,
                                                String callerEmail,
                                                boolean isSupportAgent,
                                                String clientIp);

    StatusDefinitionDto createStatusDefinition(CreateStatusDefinitionRequest request);

    AllowedTransitionDto createAllowedTransition(CreateAllowedTransitionRequest request);
}
