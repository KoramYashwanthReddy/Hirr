package com.hyrrapp.modules.support.events.service;

import com.hyrrapp.modules.support.events.dto.*;
import com.hyrrapp.modules.support.events.service.impl.EventGovernanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class EventGovernanceServiceTest {

    private EventGovernanceServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new EventGovernanceServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Should load event governance summary with verified metrics and modular monolith baseline")
    void testGetSummary() {
        EventGovernanceSummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("IN_PROCESS_ENTERPRISE_EVENT_BUS_WITH_CLOUD_EVENTS_ENVELOPE", summary.getSelectedStrategy());
        assertEquals(9, summary.getTotalEvents());
        assertEquals(7, summary.getImplementedEvents());
        assertEquals(2, summary.getPlannedEvents());
        assertTrue(summary.getEnvelopeStandard().contains("EventEnvelope"));
        assertFalse(summary.getGovernancePolicies().isEmpty());
    }

    @Test
    @DisplayName("Should retrieve all events and find event by specific code or type")
    void testGetAllEventsAndFindByCode() {
        List<EventContractDto> events = service.getAllEvents();
        assertFalse(events.isEmpty());

        Optional<EventContractDto> jobEvt = service.getEventByCode("EVT-JOB-002");
        assertTrue(jobEvt.isPresent());
        assertEquals("job.published", jobEvt.get().getEventType());
        assertEquals("Job Domain", jobEvt.get().getOwningDomain());
        assertEquals("IMPLEMENTED", jobEvt.get().getLifecycleStatus());

        Optional<EventContractDto> appEvt = service.getEventByType("application.submitted");
        assertTrue(appEvt.isPresent());
        assertEquals("EVT-APP-001", appEvt.get().getEventCode());
        assertEquals("PII", appEvt.get().getDataSensitivity());
    }

    @Test
    @DisplayName("Should filter events by owning domain correctly")
    void testGetEventsByDomain() {
        List<EventContractDto> appEvents = service.getEventsByDomain("Application Domain");
        assertEquals(2, appEvents.size());
        assertTrue(appEvents.stream().allMatch(e -> "Application Domain".equals(e.getOwningDomain())));

        List<EventContractDto> suppEvents = service.getEventsByDomain("Support Domain");
        assertEquals(2, suppEvents.size());
        assertTrue(suppEvents.stream().allMatch(e -> "PLANNED".equals(e.getLifecycleStatus())));
    }

    @Test
    @DisplayName("Should validate event governance and assert invariants")
    void testValidateEventGovernance() {
        EventValidationReportDto report = service.validateEventGovernance();
        assertNotNull(report);
        assertTrue(report.isValid());
        assertEquals(0, report.getErrorCount());
        assertEquals(9, report.getTotalEventsChecked());
        assertFalse(report.getVerifiedInvariants().isEmpty());
        assertTrue(report.getVerifiedInvariants().stream().anyMatch(inv -> inv.contains("EventEnvelope<T>")));
    }

    @Test
    @DisplayName("Should check event compatibility and return non-breaking report")
    void testCheckEventCompatibility() {
        EventCompatibilityReportDto report = service.checkEventCompatibility("job.published");
        assertNotNull(report);
        assertTrue(report.isBackwardCompatible());
        assertEquals("1.0.0", report.getTargetVersion());
        assertFalse(report.getCompatibilityAssertions().isEmpty());
    }
}

