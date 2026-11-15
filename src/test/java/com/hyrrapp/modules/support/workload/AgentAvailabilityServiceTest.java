package com.hyrrapp.modules.support.workload;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.dto.AgentAvailabilityDto;
import com.hyrrapp.modules.support.workload.dto.UpdateAvailabilityRequest;
import com.hyrrapp.modules.support.workload.dto.UpdateCapacityRequest;
import com.hyrrapp.modules.support.workload.service.impl.AgentAvailabilityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class AgentAvailabilityServiceTest {

    private ObjectMapper objectMapper;
    private SupportTicketService supportTicketService;
    private AgentAvailabilityServiceImpl availabilityService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        supportTicketService = Mockito.mock(SupportTicketService.class);
        availabilityService = new AgentAvailabilityServiceImpl(objectMapper, supportTicketService);
        availabilityService.init();
    }

    @Test
    @DisplayName("Initializes agent availability from catalog with default profiles")
    void testInitialCatalogLoading() {
        AgentAvailabilityDto sarah = availabilityService.getAgentAvailability(101L);
        assertNotNull(sarah);
        assertEquals("Sarah Agent", sarah.getDisplayName());
        assertEquals("AVAILABLE", sarah.getStatus());
        assertEquals(5, sarah.getMaxCapacity());

        AgentAvailabilityDto david = availabilityService.getAgentAvailability(103L);
        assertNotNull(david);
        assertEquals("BUSY", david.getStatus());
        assertEquals(3, david.getMaxCapacity());
    }

    @Test
    @DisplayName("Agent can self-update availability status")
    void testSelfUpdateAvailability() {
        UpdateAvailabilityRequest req = new UpdateAvailabilityRequest("BUSY", "In focused code review");
        AgentAvailabilityDto updated = availabilityService.updateMyAvailability(101L, req);

        assertEquals("BUSY", updated.getStatus());
        assertEquals("In focused code review", updated.getStatusReason());
        assertEquals(101L, updated.getUpdatedByUserId());
    }

    @Test
    @DisplayName("Throws BadRequestException for invalid availability status")
    void testInvalidStatusThrows() {
        UpdateAvailabilityRequest req = new UpdateAvailabilityRequest("ON_VACATION", "Invalid status");
        assertThrows(BadRequestException.class, () -> availabilityService.updateMyAvailability(101L, req));
    }

    @Test
    @DisplayName("Supervisor can override agent availability")
    void testSupervisorOverrideAvailability() {
        UpdateAvailabilityRequest req = new UpdateAvailabilityRequest("AWAY", "Emergency team sync");
        AgentAvailabilityDto updated = availabilityService.updateAgentAvailability(101L, req, 103L);

        assertEquals("AWAY", updated.getStatus());
        assertEquals("Emergency team sync", updated.getStatusReason());
        assertEquals(103L, updated.getUpdatedByUserId());
    }

    @Test
    @DisplayName("Supervisor can adjust agent max capacity within bounds 1-50")
    void testSupervisorUpdateCapacity() {
        UpdateCapacityRequest req = new UpdateCapacityRequest(8, "Senior queue lead load increase");
        AgentAvailabilityDto updated = availabilityService.updateAgentCapacity(101L, req, 103L);

        assertEquals(8, updated.getMaxCapacity());
        assertEquals(103L, updated.getUpdatedByUserId());

        // Out of bounds test
        assertThrows(BadRequestException.class, () -> availabilityService.updateAgentCapacity(101L, new UpdateCapacityRequest(0, "too low"), 103L));
        assertThrows(BadRequestException.class, () -> availabilityService.updateAgentCapacity(101L, new UpdateCapacityRequest(51, "too high"), 103L));
    }

    @Test
    @DisplayName("Dynamically calculates active tickets and remaining capacity from ticket service")
    void testDynamicCapacityCalculation() {
        TicketDto t1 = TicketDto.builder().id(1L).assignedAgentId(101L).status("OPEN").build();
        TicketDto t2 = TicketDto.builder().id(2L).assignedAgentId(101L).status("IN_PROGRESS").build();
        TicketDto t3 = TicketDto.builder().id(3L).assignedAgentId(101L).status("RESOLVED").build(); // closed, ignored
        TicketDto t4 = TicketDto.builder().id(4L).assignedAgentId(102L).status("OPEN").build(); // other agent

        when(supportTicketService.getAllTickets()).thenReturn(List.of(t1, t2, t3, t4));

        AgentAvailabilityDto dto = availabilityService.getAgentAvailability(101L);
        assertEquals(2, dto.getActiveTicketsCount());
        assertEquals(3, dto.getRemainingCapacity()); // max 5 - 2 = 3
    }

    @Test
    @DisplayName("Filters agent availabilities by company scope")
    void testGetAllAgentAvailabilitiesScopeFilter() {
        List<AgentAvailabilityDto> globalAgents = availabilityService.getAllAgentAvailabilities("GLOBAL");
        assertTrue(globalAgents.size() >= 5);

        List<AgentAvailabilityDto> acmeAgents = availabilityService.getAllAgentAvailabilities("COMP-ACME-CORP");
        assertTrue(acmeAgents.stream().anyMatch(a -> a.getUserId().equals(105L)));
    }
}

