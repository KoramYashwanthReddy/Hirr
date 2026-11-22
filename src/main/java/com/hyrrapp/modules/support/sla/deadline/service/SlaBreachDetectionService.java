package com.hyrrapp.modules.support.sla.deadline.service;

import com.hyrrapp.modules.support.sla.deadline.dto.BreachEvaluationSummaryDto;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaBreachRecordDto;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SlaBreachDetectionService {

    List<SlaBreachRecordDto> evaluateTicketBreaches(String ticketReference, Instant asOfTime);

    BreachEvaluationSummaryDto evaluateAllActiveDeadlines(Instant asOfTime);

    List<SlaBreachRecordDto> listBreaches(SlaCommitmentType commitmentType, BreachStatus status, String ticketReference, Instant fromTime, Instant toTime, int page, int size);

    List<SlaBreachRecordDto> listBreachesForTenant(SlaCommitmentType commitmentType, BreachStatus status, String ticketReference,
                                                   Instant fromTime, Instant toTime, int page, int size, String tenantId);

    Optional<SlaBreachRecordDto> getBreachById(String breachId);

    void onQualifyingFirstResponseRecorded(String ticketReference, Instant responseTime, String senderRole, String actor);

    void onTicketResolved(String ticketReference, Instant resolvedTime, String actor);

    void onTicketReopened(String ticketReference, Instant reopenedTime, String actor);

    void onTicketCancelled(String ticketReference, Instant cancelledTime, String actor);

    void onTicketStatusChanged(String ticketReference, String targetStatus, Instant transitionTime, String actor, String reason);
}

