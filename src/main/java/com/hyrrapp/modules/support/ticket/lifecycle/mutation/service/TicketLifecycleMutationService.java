package com.hyrrapp.modules.support.ticket.lifecycle.mutation.service;

import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto.*;

import java.util.List;

public interface TicketLifecycleMutationService {

    CustomerLifecycleOptionsDto getLifecycleOptions(String publicReference, Long callerUserId, boolean isSupportAgent);

    TicketDto reopenTicket(String publicReference, TicketReopenRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp);

    TicketDto cancelTicket(String publicReference, TicketCancelRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp);

    TicketFollowUpRecordDto submitFollowUp(String publicReference, TicketFollowUpRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp);

    ResolutionConfirmationRecordDto confirmResolution(String publicReference, ResolutionConfirmationRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp);

    List<TicketFollowUpRecordDto> getFollowUps(String publicReference, Long callerUserId, boolean isSupportAgent);

    List<ResolutionConfirmationRecordDto> getResolutionConfirmations(String publicReference, Long callerUserId, boolean isSupportAgent);
}

