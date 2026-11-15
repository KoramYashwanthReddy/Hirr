package com.hyrrapp.modules.support.workload;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.workload.controller.AgentAvailabilityController;
import com.hyrrapp.modules.support.workload.controller.AgentSkillController;
import com.hyrrapp.modules.support.workload.controller.AgentWorkloadController;
import com.hyrrapp.modules.support.workload.dto.*;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import com.hyrrapp.modules.support.workload.service.AgentSkillService;
import com.hyrrapp.modules.support.workload.service.AgentWorkloadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AgentWorkloadControllerTest {

    private MockMvc mockMvcAvailability;
    private MockMvc mockMvcSkill;
    private MockMvc mockMvcWorkload;

    private AgentAvailabilityService availabilityService;
    private AgentSkillService skillService;
    private AgentWorkloadService workloadService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        availabilityService = Mockito.mock(AgentAvailabilityService.class);
        skillService = Mockito.mock(AgentSkillService.class);
        workloadService = Mockito.mock(AgentWorkloadService.class);
        objectMapper = new ObjectMapper();

        mockMvcAvailability = MockMvcBuilders.standaloneSetup(new AgentAvailabilityController(availabilityService)).build();
        mockMvcSkill = MockMvcBuilders.standaloneSetup(new AgentSkillController(skillService)).build();
        mockMvcWorkload = MockMvcBuilders.standaloneSetup(new AgentWorkloadController(workloadService)).build();

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "agent@hyrrapp.com", "n/a", List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("GET /api/v1/support/agent/me/availability returns agent availability")
    void testGetMyAvailability() throws Exception {
        AgentAvailabilityDto dto = new AgentAvailabilityDto(
                101L, "Sarah Agent", "agent@hyrrapp.com", "ROLE_SUPPORT_AGENT",
                "GLOBAL", "AVAILABLE", "Online", 5, 2, 3, Instant.now(), 101L, 1L
        );
        when(availabilityService.getAgentAvailability(anyLong())).thenReturn(dto);

        mockMvcAvailability.perform(get("/api/v1/support/agent/me/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.maxCapacity").value(5))
                .andExpect(jsonPath("$.remainingCapacity").value(3));
    }

    @Test
    @DisplayName("PUT /api/v1/support/agent/me/availability updates availability")
    void testUpdateMyAvailability() throws Exception {
        AgentAvailabilityDto updated = new AgentAvailabilityDto(
                101L, "Sarah Agent", "agent@hyrrapp.com", "ROLE_SUPPORT_AGENT",
                "GLOBAL", "BUSY", "In escalation meeting", 5, 2, 3, Instant.now(), 101L, 2L
        );
        when(availabilityService.updateMyAvailability(anyLong(), any())).thenReturn(updated);

        UpdateAvailabilityRequest req = new UpdateAvailabilityRequest("BUSY", "In escalation meeting");

        mockMvcAvailability.perform(put("/api/v1/support/agent/me/availability")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BUSY"));
    }

    @Test
    @DisplayName("GET /api/v1/support/skills returns skills catalogue")
    void testGetSkillsCatalogue() throws Exception {
        SupportSkillDto s1 = new SupportSkillDto(1L, "SKILL-BILLING-PAYMENTS", "Billing, Invoicing & Tax", "Stripe webhooks", "GLOBAL", true);
        when(skillService.getAllSkills(any())).thenReturn(List.of(s1));

        mockMvcSkill.perform(get("/api/v1/support/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].skillCode").value("SKILL-BILLING-PAYMENTS"));
    }

    @Test
    @DisplayName("POST /api/v1/support/agent/me/skills enrolls new agent skill")
    void testAddMySkill() throws Exception {
        AgentSkillDto created = new AgentSkillDto(
                1L, 101L, "SKILL-DATABASE-PERF", "Database Replication", "Latency",
                "INTERMEDIATE", "PROPOSED", null, null, Instant.now()
        );
        when(skillService.addAgentSkill(anyLong(), any())).thenReturn(created);

        AddAgentSkillRequest req = new AddAgentSkillRequest("SKILL-DATABASE-PERF", "INTERMEDIATE");

        mockMvcSkill.perform(post("/api/v1/support/agent/me/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("PROPOSED"));
    }

    @Test
    @DisplayName("GET /api/v1/support/agent/me/workload returns workload stats")
    void testGetMyWorkload() throws Exception {
        AgentWorkloadDto dto = new AgentWorkloadDto(
                101L, "Sarah Agent", "agent@hyrrapp.com", "ROLE_SUPPORT_AGENT", "GLOBAL",
                "AVAILABLE", "Online", 5, 2, 3, 40.0,
                Map.of("OPEN", 2), Map.of("HIGH", 2), List.of("QUEUE-GENERAL-INTAKE"), List.of()
        );
        when(workloadService.getAgentWorkload(anyLong())).thenReturn(dto);

        mockMvcWorkload.perform(get("/api/v1/support/agent/me/workload"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeTicketCount").value(2))
                .andExpect(jsonPath("$.utilizationPercent").value(40.0));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{ref}/assignment-recommendations returns deterministic recommendation")
    void testGetAssignmentRecommendations() throws Exception {
        AgentCandidateDto cand = new AgentCandidateDto(
                101L, "Sarah Agent", "agent@hyrrapp.com", "ROLE_SUPPORT_AGENT", "AVAILABLE",
                2, 5, 3, 85, "Available and matching billing skills", true, List.of("Billing"), true, true
        );
        AssignmentRecommendationDto rec = new AssignmentRecommendationDto(
                "HIRR-TCK-001", "QUEUE-GENERAL-INTAKE", "HIGH", "BILLING",
                cand, List.of(cand), "Recommended Sarah Agent", Instant.now()
        );
        when(workloadService.getAssignmentRecommendations("HIRR-TCK-001")).thenReturn(rec);

        mockMvcWorkload.perform(get("/api/v1/support/tickets/HIRR-TCK-001/assignment-recommendations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedAgent.displayName").value("Sarah Agent"))
                .andExpect(jsonPath("$.recommendedAgent.suitabilityScore").value(85));
    }
}

