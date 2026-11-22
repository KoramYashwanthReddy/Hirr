package com.hyrrapp.modules.support.sla.deadline.service;

import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaDeadlineHistoryDto;
import com.hyrrapp.modules.support.sla.deadline.dto.TicketSlaDeadlineDto;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SlaDeadlineCalculationService {

    List<TicketSlaDeadlineDto> calculateDeadlinesForTicket(String ticketReference, Instant createdAt, String actor);

    List<TicketSlaDeadlineDto> recalculateDeadlinesForTicket(String ticketReference, String reason, String triggerEvent, String actor);

    Optional<TicketSlaDeadlineDto> getTicketDeadline(String ticketReference, SlaCommitmentType commitmentType);

    List<TicketSlaDeadlineDto> getTicketDeadlines(String ticketReference);

    List<TicketSlaDeadlineDto> listDeadlines(DeadlineStatus status, SlaCommitmentType commitmentType, String tenantId, int page, int size);

    void updateDeadlineStatus(String deadlineId, DeadlineStatus status, Instant completionTime, Instant breachedTime, Long overdueMinutes);

    List<SlaDeadlineHistoryDto> getDeadlineHistory(String deadlineId);

    Optional<TicketSlaDeadlineDto> getDeadlineById(String deadlineId);
}
