package com.hyrrapp.modules.support.events.service;

import com.hyrrapp.modules.support.events.dto.*;

import java.util.List;
import java.util.Optional;

public interface EventGovernanceService {
    EventGovernanceSummaryDto getSummary();
    List<EventContractDto> getAllEvents();
    Optional<EventContractDto> getEventByCode(String code);
    Optional<EventContractDto> getEventByType(String type);
    List<EventContractDto> getEventsByDomain(String domain);
    EventValidationReportDto validateEventGovernance();
    EventCompatibilityReportDto checkEventCompatibility(String eventType);
}

