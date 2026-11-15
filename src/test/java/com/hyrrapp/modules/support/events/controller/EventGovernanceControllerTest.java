package com.hyrrapp.modules.support.events.controller;

import com.hyrrapp.modules.support.events.dto.*;
import com.hyrrapp.modules.support.events.service.EventGovernanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class EventGovernanceControllerTest {

    @Mock
    private EventGovernanceService eventGovernanceService;

    @InjectMocks
    private EventGovernanceController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/events/summary returns 200 with summary payload")
    void testGetSummary() throws Exception {
        EventGovernanceSummaryDto summary = EventGovernanceSummaryDto.builder()
                .selectedStrategy("IN_PROCESS_ENTERPRISE_EVENT_BUS_WITH_CLOUD_EVENTS_ENVELOPE")
                .totalEvents(9)
                .implementedEvents(7)
                .plannedEvents(2)
                .envelopeStandard("CloudEvents-aligned EventEnvelope<T>")
                .governancePolicies(List.of("Strict DTO boundary enforced"))
                .build();

        when(eventGovernanceService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/events/summary")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedStrategy").value("IN_PROCESS_ENTERPRISE_EVENT_BUS_WITH_CLOUD_EVENTS_ENVELOPE"))
                .andExpect(jsonPath("$.totalEvents").value(9))
                .andExpect(jsonPath("$.implementedEvents").value(7));
    }

    @Test
    @DisplayName("GET /api/v1/support/events returns 200 with event array")
    void testGetAllEvents() throws Exception {
        EventContractDto event = EventContractDto.builder()
                .eventCode("EVT-JOB-002")
                .eventName("JobPublished")
                .eventType("job.published")
                .owningDomain("Job Domain")
                .lifecycleStatus("IMPLEMENTED")
                .build();

        when(eventGovernanceService.getAllEvents()).thenReturn(List.of(event));

        mockMvc.perform(get("/api/v1/support/events")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventCode").value("EVT-JOB-002"))
                .andExpect(jsonPath("$[0].eventType").value("job.published"));
    }

    @Test
    @DisplayName("GET /api/v1/support/events/{code} returns 200 on hit and 404 on miss")
    void testGetEventByCode() throws Exception {
        EventContractDto event = EventContractDto.builder()
                .eventCode("EVT-APP-001")
                .eventName("ApplicationSubmitted")
                .build();

        when(eventGovernanceService.getEventByCode("EVT-APP-001")).thenReturn(Optional.of(event));
        when(eventGovernanceService.getEventByCode("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/events/EVT-APP-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventCode").value("EVT-APP-001"));

        mockMvc.perform(get("/api/v1/support/events/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/events/validate returns 200 with validation report")
    void testValidateEventGovernance() throws Exception {
        EventValidationReportDto report = EventValidationReportDto.builder()
                .valid(true)
                .totalEventsChecked(9)
                .passedChecks(9)
                .errorCount(0)
                .warningCount(0)
                .errorMessages(List.of())
                .warningMessages(List.of())
                .verifiedInvariants(List.of("CloudEvents standard enforced"))
                .build();

        when(eventGovernanceService.validateEventGovernance()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/events/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalEventsChecked").value(9));
    }

    @Test
    @DisplayName("GET /api/v1/support/events/{type}/compatibility returns 200 with compatibility report")
    void testCheckEventCompatibility() throws Exception {
        EventCompatibilityReportDto report = EventCompatibilityReportDto.builder()
                .eventType("job.published")
                .targetVersion("1.0.0")
                .backwardCompatible(true)
                .compatibilityAssertions(List.of("Backward additive"))
                .potentialRisks(List.of())
                .migrationAdvice("Conforms to backward compatibility.")
                .build();

        when(eventGovernanceService.checkEventCompatibility("job.published")).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/events/job.published/compatibility"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backwardCompatible").value(true))
                .andExpect(jsonPath("$.targetVersion").value("1.0.0"));
    }
}

