package com.hyrrapp.modules.support.team;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.team.controller.SupportTeamController;
import com.hyrrapp.modules.support.team.dto.*;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SupportTeamControllerTest {

    @Mock
    private SupportTeamService teamService;

    @InjectMocks
    private SupportTeamController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/teams/summary returns 200 OK with summary KPIs")
    void testGetSummary() throws Exception {
        SupportTeamSummaryDto summary = SupportTeamSummaryDto.builder()
                .totalTeams(5)
                .activeTeams(5)
                .totalMemberships(5)
                .activeMemberships(5)
                .globalTeamsCount(4)
                .companyTeamsCount(1)
                .availableDepartments(List.of("CUSTOMER_SUPPORT", "TECHNICAL_OPERATIONS"))
                .build();

        when(teamService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/teams/summary")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTeams").value(5))
                .andExpect(jsonPath("$.activeTeams").value(5))
                .andExpect(jsonPath("$.globalTeamsCount").value(4));
    }

    @Test
    @DisplayName("GET /api/v1/support/teams returns 200 OK with teams list")
    void testGetTeams() throws Exception {
        SupportTeamDto t1 = SupportTeamDto.builder()
                .teamId("STM-GLOBAL-TIER1")
                .name("Tier 1 Global Intake & Triage")
                .department("CUSTOMER_SUPPORT")
                .scopeType("GLOBAL")
                .status("ACTIVE")
                .build();

        when(teamService.getTeams(any(), any(), any())).thenReturn(List.of(t1));

        mockMvc.perform(get("/api/v1/support/teams")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].teamId").value("STM-GLOBAL-TIER1"))
                .andExpect(jsonPath("$[0].department").value("CUSTOMER_SUPPORT"));
    }

    @Test
    @DisplayName("GET /api/v1/support/teams/{teamId} returns 200 OK when found")
    void testGetTeamById() throws Exception {
        SupportTeamDto t1 = SupportTeamDto.builder()
                .teamId("STM-GLOBAL-TIER1")
                .name("Tier 1 Global Intake & Triage")
                .department("CUSTOMER_SUPPORT")
                .scopeType("GLOBAL")
                .status("ACTIVE")
                .build();

        when(teamService.getTeamById("STM-GLOBAL-TIER1")).thenReturn(Optional.of(t1));

        mockMvc.perform(get("/api/v1/support/teams/STM-GLOBAL-TIER1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamId").value("STM-GLOBAL-TIER1"))
                .andExpect(jsonPath("$.name").value("Tier 1 Global Intake & Triage"));
    }

    @Test
    @DisplayName("POST /api/v1/support/teams returns 201 Created with created team")
    void testCreateTeam() throws Exception {
        CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                .name("Tier 2 Integration Engineers")
                .description("Team handling API integrations")
                .department("TECHNICAL_OPERATIONS")
                .scopeType("GLOBAL")
                .reason("Forming API integrations support team")
                .build();

        SupportTeamDto created = SupportTeamDto.builder()
                .teamId("STM-API-INT")
                .name("Tier 2 Integration Engineers")
                .department("TECHNICAL_OPERATIONS")
                .scopeType("GLOBAL")
                .status("ACTIVE")
                .build();

        when(teamService.createTeam(any(CreateSupportTeamRequest.class), any())).thenReturn(created);

        mockMvc.perform(post("/api/v1/support/teams")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.teamId").value("STM-API-INT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /api/v1/support/teams/{teamId}/members returns 201 Created")
    void testAddTeamMember() throws Exception {
        AddTeamMemberRequest req = AddTeamMemberRequest.builder()
                .userId(101L)
                .userEmail("agent.new@hyrrapp.com")
                .teamRole("MEMBER")
                .reason("Onboarding agent to team")
                .build();

        SupportTeamMembershipDto mem = SupportTeamMembershipDto.builder()
                .membershipId("MEM-NEW-1")
                .teamId("STM-GLOBAL-TIER1")
                .userId(101L)
                .userEmail("agent.new@hyrrapp.com")
                .teamRole("MEMBER")
                .status("ACTIVE")
                .build();

        when(teamService.addTeamMember(eq("STM-GLOBAL-TIER1"), any(AddTeamMemberRequest.class), any())).thenReturn(mem);

        mockMvc.perform(post("/api/v1/support/teams/STM-GLOBAL-TIER1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.membershipId").value("MEM-NEW-1"))
                .andExpect(jsonPath("$.userId").value(101));
    }
}

