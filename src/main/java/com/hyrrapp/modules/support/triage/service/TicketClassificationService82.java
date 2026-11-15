package com.hyrrapp.modules.support.triage.service;

import com.hyrrapp.modules.support.triage.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TicketClassificationService82 {
    TicketClassificationResponse requestClassification(String ticketReference, String actorUserId, String actorRole);
    TicketClassificationResponse getLatestClassification(String ticketReference);
    List<TicketClassificationResponse> getClassificationHistory(String ticketReference);
    TicketClassificationResponse reviewClassification(String ticketReference, Long classificationId, ReviewClassificationRequest request, String actorUserId, String actorRole);
}

