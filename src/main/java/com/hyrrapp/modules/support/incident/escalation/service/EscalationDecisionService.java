package com.hyrrapp.modules.support.incident.escalation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.escalation.dto.EscalationDecisionResponse;
import com.hyrrapp.modules.support.incident.escalation.dto.RecordManagerialDecisionRequest;

import java.util.List;

public interface EscalationDecisionService {

    EscalationDecisionResponse recordDecision(RecordManagerialDecisionRequest req, UserPrincipal principal);

    EscalationDecisionResponse getDecisionById(Long id, UserPrincipal principal);

    EscalationDecisionResponse getDecisionByReference(String reference, UserPrincipal principal);

    List<EscalationDecisionResponse> getDecisionsByEscalationId(Long escalationId, UserPrincipal principal);

    List<EscalationDecisionResponse> getDecisionsByComplaintId(Long complaintId, UserPrincipal principal);
}

