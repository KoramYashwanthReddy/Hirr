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
@DisplayName("Module 90: Super Admin Dual-Control Approval Controller Tests")
class SuperAdminDualControlApprovalControllerTest {

    @Mock
    private PrivilegedActionApprovalService approvalService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        SuperAdminDualControlApprovalController controller =
                new SuperAdminDualControlApprovalController(approvalService);

        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setObjectMapper(objectMapper);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(converter)
                .build();
    }

    @Test
    @DisplayName("POST /requests creates a pending privileged action request")
    void submitRequest_returnsOk() throws Exception {
        SubmitPrivilegedActionRequest request = SubmitPrivilegedActionRequest.builder()
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .targetEntityType("POLICY")
                .targetEntityId("POL-100")
                .requestReason("Policy update justification requirement")
                .proposedPayloadJson("{\"name\":\"test\"}")
                .build();

        PrivilegedActionApprovalRequestDto responseDto = PrivilegedActionApprovalRequestDto.builder()
                .requestReference("PAR-20260401-0001")
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .scope(PrivilegedActionScope.GLOBAL)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .build();

        when(approvalService.submitRequest(any(), any(SubmitPrivilegedActionRequest.class))).thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/superadmin/governance/dual-control/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.requestReference").value("PAR-20260401-0001"))
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"));
    }

    @Test
    @DisplayName("GET /requests returns paginated list of approval requests")
    void listRequests_returnsPage() throws Exception {
        PrivilegedActionApprovalRequestDto item = PrivilegedActionApprovalRequestDto.builder()
                .requestReference("PAR-20260401-0002")
                .actionType(PrivilegedActionType.ACTIVATE_EMERGENCY_CONTROL)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .build();

        when(approvalService.searchRequests(any(), any(ApprovalSearchFilter.class), any()))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/superadmin/governance/dual-control/requests")
                        .param("status", "PENDING_APPROVAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].requestReference").value("PAR-20260401-0002"));
    }

    @Test
    @DisplayName("GET /requests/{reference} returns detailed request with decision history")
    void getRequestDetail_returnsDetail() throws Exception {
        PrivilegedActionDetailDto detail = PrivilegedActionDetailDto.builder()
                .request(PrivilegedActionApprovalRequestDto.builder()
                        .requestReference("PAR-20260401-0003")
                        .status(ApprovalRequestStatus.APPROVED)
                        .build())
                .decisionHistory(Collections.emptyList())
                .build();

        when(approvalService.getRequestDetail(any(), eq("PAR-20260401-0003"))).thenReturn(detail);

        mockMvc.perform(get("/api/v1/superadmin/governance/dual-control/requests/PAR-20260401-0003"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.request.requestReference").value("PAR-20260401-0003"));
    }

    @Test
    @DisplayName("POST /requests/{reference}/approve approves the request")
    void approveRequest_returnsOk() throws Exception {
        DecisionRequest decision = DecisionRequest.builder()
                .decision("APPROVE")
                .decisionReason("Verified and valid")
                .build();

        PrivilegedActionApprovalRequestDto result = PrivilegedActionApprovalRequestDto.builder()
                .requestReference("PAR-20260401-0004")
                .status(ApprovalRequestStatus.APPROVED)
                .build();

        when(approvalService.approveRequest(any(), eq("PAR-20260401-0004"), any(DecisionRequest.class), any(), any())).thenReturn(result);

        mockMvc.perform(post("/api/v1/superadmin/governance/dual-control/requests/PAR-20260401-0004/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(decision)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("APPROVED"));
    }

    @Test
    @DisplayName("POST /requests/{reference}/reject rejects the request")
    void rejectRequest_returnsOk() throws Exception {
        DecisionRequest decision = DecisionRequest.builder()
                .decision("REJECT")
                .decisionReason("Exceeds risk tolerance")
                .build();

        PrivilegedActionApprovalRequestDto result = PrivilegedActionApprovalRequestDto.builder()
                .requestReference("PAR-20260401-0005")
                .status(ApprovalRequestStatus.REJECTED)
                .build();

        when(approvalService.rejectRequest(any(), eq("PAR-20260401-0005"), any(DecisionRequest.class), any(), any())).thenReturn(result);

        mockMvc.perform(post("/api/v1/superadmin/governance/dual-control/requests/PAR-20260401-0005/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(decision)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
    }

    @Test
    @DisplayName("POST /requests/{reference}/cancel cancels the request")
    void cancelRequest_returnsOk() throws Exception {
        PrivilegedActionApprovalRequestDto result = PrivilegedActionApprovalRequestDto.builder()
                .requestReference("PAR-20260401-0006")
                .status(ApprovalRequestStatus.CANCELLED)
                .build();

        when(approvalService.cancelRequest(any(), eq("PAR-20260401-0006"), any(), any(), any())).thenReturn(result);

        mockMvc.perform(post("/api/v1/superadmin/governance/dual-control/requests/PAR-20260401-0006/cancel")
                        .param("reason", "Withdrawn by requester"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("POST /requests/{reference}/execute executes the approved action")
    void executeApprovedAction_returnsOk() throws Exception {
        ExecutePrivilegedActionResultDto execResult = ExecutePrivilegedActionResultDto.builder()
                .requestReference("PAR-20260401-0007")
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .status(ApprovalRequestStatus.EXECUTED)
                .success(true)
                .executionSummary("Action successfully dispatched and executed")
                .build();

        when(approvalService.executeApprovedAction(any(), eq("PAR-20260401-0007"), any(), any())).thenReturn(execResult);

        mockMvc.perform(post("/api/v1/superadmin/governance/dual-control/requests/PAR-20260401-0007/execute"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("EXECUTED"))
                .andExpect(jsonPath("$.data.success").value(true));
    }

    @Test
    @DisplayName("GET /overview returns overview dashboard metrics")
    void getOverviewMetrics_returnsMetrics() throws Exception {
        ApprovalOverviewMetricsDto metrics = ApprovalOverviewMetricsDto.builder()
                .pendingApprovalCount(3L)
                .approvedAwaitingExecutionCount(5L)
                .rejectedCount(1L)
                .executedSuccessfullyCount(4L)
                .cancelledCount(0L)
                .expiredCount(0L)
                .totalRequests(13L)
                .build();

        when(approvalService.getOverviewMetrics(any(), any())).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/superadmin/governance/dual-control/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.pendingApprovalCount").value(3))
                .andExpect(jsonPath("$.data.totalRequests").value(13));
    }
}
