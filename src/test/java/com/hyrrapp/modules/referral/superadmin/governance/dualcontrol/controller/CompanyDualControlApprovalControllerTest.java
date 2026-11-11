package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto.*;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionScope;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.service.PrivilegedActionApprovalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 90: Company Dual-Control Approval Controller Tests")
class CompanyDualControlApprovalControllerTest {

    @Mock
    private PrivilegedActionApprovalService approvalService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        CompanyDualControlApprovalController controller =
                new CompanyDualControlApprovalController(approvalService);

        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setObjectMapper(objectMapper);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(converter)
                .build();
    }

    @Test
    @DisplayName("POST /company/{companyId}/governance/dual-control/requests submits company-scoped request")
    void submitCompanyRequest_success() throws Exception {
        SubmitPrivilegedActionRequest request = SubmitPrivilegedActionRequest.builder()
                .actionType(PrivilegedActionType.AUTHORIZE_CREDIT_ADJUSTMENT)
                .targetEntityType("DISPUTE_ADJUSTMENT")
                .targetEntityId("ADJ-100")
                .requestReason("Tenant-scoped credit adjustment authorization")
                .proposedPayloadJson("{\"rewardAmount\":2000}")
                .build();

        PrivilegedActionApprovalRequestDto responseDto = PrivilegedActionApprovalRequestDto.builder()
                .requestReference("PAR-COMP-001")
                .actionType(PrivilegedActionType.AUTHORIZE_CREDIT_ADJUSTMENT)
                .scope(PrivilegedActionScope.TENANT)
                .companyId(10L)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .build();

        when(approvalService.submitRequest(any(), any(SubmitPrivilegedActionRequest.class))).thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/company/10/governance/dual-control/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.requestReference").value("PAR-COMP-001"))
                .andExpect(jsonPath("$.data.companyId").value(10));
    }

    @Test
    @DisplayName("GET /company/{companyId}/governance/dual-control/requests lists company requests")
    void listCompanyRequests_success() throws Exception {
        PrivilegedActionApprovalRequestDto item = PrivilegedActionApprovalRequestDto.builder()
                .requestReference("PAR-COMP-002")
                .companyId(10L)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .build();

        when(approvalService.searchRequests(any(), any(ApprovalSearchFilter.class), any()))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/company/10/governance/dual-control/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].requestReference").value("PAR-COMP-002"));
    }

    @Test
    @DisplayName("POST /company/{companyId}/governance/dual-control/requests/{ref}/approve approves company request")
    void approveCompanyRequest_success() throws Exception {
        DecisionRequest decision = DecisionRequest.builder()
                .decision("APPROVE")
                .decisionReason("Approved by secondary admin")
                .build();

        PrivilegedActionApprovalRequestDto approved = PrivilegedActionApprovalRequestDto.builder()
                .requestReference("PAR-COMP-003")
                .companyId(10L)
                .status(ApprovalRequestStatus.APPROVED)
                .build();

        when(approvalService.approveRequest(any(), eq("PAR-COMP-003"), any(DecisionRequest.class), any(), any())).thenReturn(approved);

        mockMvc.perform(post("/api/v1/company/10/governance/dual-control/requests/PAR-COMP-003/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(decision)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("APPROVED"));
    }

    @Test
    @DisplayName("GET /company/{companyId}/governance/dual-control/overview returns company metrics")
    void getCompanyOverview_success() throws Exception {
        ApprovalOverviewMetricsDto metrics = ApprovalOverviewMetricsDto.builder()
                .pendingApprovalCount(2L)
                .approvedAwaitingExecutionCount(3L)
                .totalRequests(5L)
                .build();

        when(approvalService.getOverviewMetrics(any(), eq(10L))).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/company/10/governance/dual-control/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.pendingApprovalCount").value(2))
                .andExpect(jsonPath("$.data.totalRequests").value(5));
    }
}
