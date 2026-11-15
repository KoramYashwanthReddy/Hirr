package com.hyrrapp.modules.support.escalation.service;

import com.hyrrapp.modules.support.escalation.dto.EscalationHistoryDto;
import com.hyrrapp.modules.support.escalation.dto.EscalationInstanceDto;
import com.hyrrapp.modules.support.escalation.dto.EscalationState;
import com.hyrrapp.modules.support.escalation.dto.TriggerEscalationRequest;

import java.util.List;
import java.util.Optional;

public interface EscalationExecutionService {

    EscalationInstanceDto triggerEscalation(TriggerEscalationRequest request, String actor, String actorRole);

    EscalationInstanceDto acknowledgeEscalation(String escalationId, String actor, String reason);

    EscalationInstanceDto advanceEscalation(String escalationId, String actor, String actorRole, String reason);

    EscalationInstanceDto retryEscalation(String escalationId, String actor, String actorRole);

    EscalationInstanceDto cancelEscalation(String escalationId, String actor, String reason);

    Optional<EscalationInstanceDto> getEscalationById(String escalationId);

    List<EscalationInstanceDto> getEscalationsForTicket(String ticketReference);

    List<EscalationInstanceDto> listEscalations(EscalationState status, String ticketReference, int page, int size);

    List<EscalationHistoryDto> getEscalationHistory(String escalationId);
}

