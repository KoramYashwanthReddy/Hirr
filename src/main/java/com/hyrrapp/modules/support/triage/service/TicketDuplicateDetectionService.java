package com.hyrrapp.modules.support.triage.service;

import com.hyrrapp.modules.support.triage.dto.ReviewDuplicateCandidateRequest;
import com.hyrrapp.modules.support.triage.dto.TicketDuplicateCandidateResponse;

import java.util.List;

public interface TicketDuplicateDetectionService {
    List<TicketDuplicateCandidateResponse> detectDuplicates(String ticketReference, String actorUserId, String actorRole);
    List<TicketDuplicateCandidateResponse> getDuplicateCandidates(String ticketReference);
    TicketDuplicateCandidateResponse reviewCandidate(String ticketReference, Long candidateId, ReviewDuplicateCandidateRequest request, String actorUserId, String actorRole);
}

