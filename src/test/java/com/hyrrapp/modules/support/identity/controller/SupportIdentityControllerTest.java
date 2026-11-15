package com.hyrrapp.modules.support.identity.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.identity.dto.*;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SupportIdentityControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private SupportIdentityService supportIdentityService;

    @InjectMocks
    private SupportIdentityController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/identity/summary returns 200 with summary payload")
    void testGetSummary() throws Exception {
        SupportIdentitySummaryDto summary = SupportIdentitySummaryDto.builder()
                .canonicalAuthority("com.hyrrapp.modules.auth (users table)")
                .passwordAuthority("HirrApp BCrypt Password Encoder")
                .totalAssignments(8)
                .activeAssignments(6)
                .totalCatalogRoles(5)
                .build();

        when(supportIdentityService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/identity/summary")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canonicalAuthority").value("com.hyrrapp.modules.auth (users table)"))
                .andExpect(jsonPath("$.totalAssignments").value(8))
                .andExpect(jsonPath("$.activeAssignments").value(6));
    }

    @Test
    @DisplayName("GET /api/v1/support/identity/roles returns 200 with role catalog")
    void testGetRoles() throws Exception {
        SupportRoleCatalogDto role = SupportRoleCatalogDto.builder()
                .role("SUPPORT_AGENT")
                .title("Tier 1 Support Agent")
                .build();

        when(supportIdentityService.getRolesCatalog()).thenReturn(List.of(role));

        mockMvc.perform(get("/api/v1/support/identity/roles")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].role").value("SUPPORT_AGENT"))
                .andExpect(jsonPath("$[0].title").value("Tier 1 Support Agent"));
    }

    @Test
    @DisplayName("GET /api/v1/support/identity/assignments returns 200 with assignment list")
    void testGetAssignments() throws Exception {
        SupportRoleAssignmentDto assignment = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-1001")
                .userEmail("agent@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .status("ACTIVE")
                .build();

        when(supportIdentityService.getAssignments(any(), any(), any())).thenReturn(List.of(assignment));

        mockMvc.perform(get("/api/v1/support/identity/assignments")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assignmentId").value("SRA-1001"))
                .andExpect(jsonPath("$[0].userEmail").value("agent@hyrrapp.com"));
    }

    @Test
    @DisplayName("POST /api/v1/support/identity/assignments creates and returns 200")
    void testCreateAssignment() throws Exception {
        CreateSupportAssignmentRequest req = CreateSupportAssignmentRequest.builder()
                .userId(10L)
                .userEmail("agent10@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .scopeType("GLOBAL")
                .assignmentReason("Support onboarding")
                .build();

        SupportRoleAssignmentDto created = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-1009")
                .userId(10L)
                .userEmail("agent10@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .status("ACTIVE")
                .build();

        when(supportIdentityService.createAssignment(any(CreateSupportAssignmentRequest.class), any())).thenReturn(created);

        mockMvc.perform(post("/api/v1/support/identity/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentId").value("SRA-1009"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("PUT /api/v1/support/identity/assignments/{id}/status updates status and returns 200")
    void testUpdateStatus() throws Exception {
        UpdateSupportAssignmentStatusRequest req = UpdateSupportAssignmentStatusRequest.builder()
                .status("SUSPENDED")
                .reason("Security audit")
                .build();

        SupportRoleAssignmentDto updated = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-1001")
                .status("SUSPENDED")
                .build();

        when(supportIdentityService.updateAssignmentStatus(eq("SRA-1001"), any(UpdateSupportAssignmentStatusRequest.class), any()))
                .thenReturn(Optional.of(updated));
        when(supportIdentityService.updateAssignmentStatus(eq("UNKNOWN"), any(UpdateSupportAssignmentStatusRequest.class), any()))
                .thenReturn(Optional.empty());

        mockMvc.perform(put("/api/v1/support/identity/assignments/SRA-1001/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(put("/api/v1/support/identity/assignments/UNKNOWN/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());
    }
}

