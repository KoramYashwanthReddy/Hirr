package com.hyrrapp.modules.support.sla.service;

import com.hyrrapp.modules.support.sla.dto.ClockTransitionRequest;
import com.hyrrapp.modules.support.sla.dto.SlaClockTransitionDto;
import com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TicketSlaClockService {

    List<TicketSlaClockDto> getTicketClocks(String ticketReference);

    Optional<TicketSlaClockDto> getClockById(String clockId);

    List<TicketSlaClockDto> initializeClocksForTicket(String ticketReference, Instant createdAt, String actor);

    TicketSlaClockDto transitionClock(String clockId, ClockTransitionRequest request, String actor);

    List<TicketSlaClockDto> handleTicketLifecycleEvent(String ticketReference, String eventType, Instant eventTime, String actor, String reason);

    List<SlaClockTransitionDto> getClockTransitions(String clockId);
}

