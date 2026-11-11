package com.hyrrapp.modules.fraudqueue.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.model.*;
import com.hyrrapp.modules.fraudqueue.service.FraudReviewQueueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 26: Fraud Review Queue Controller Tests")
class FraudReviewQueueControllerTest {

    private MockMvc mockMvc;

    @Mock
    private FraudReviewQueueService queueService;

    @InjectMocks
    private FraudReviewQueueController controller;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("POST /cases creates case and returns 200 OK")
    void testCreateCase() throws Exception {
        InvestigationCaseDto dto = InvestigationCaseDto.builder()
                .id(1L)
                .caseReference("FRC-XYZ12345")
                .companyId(10L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-100")
                .priority(CasePriority.HIGH)
                .status(CaseStatus.NEW)
                .build();

        when(queueService.createCase(any(), any(), any())).thenReturn(dto);

        CreateCaseRequest req = CreateCaseRequest.builder()
                .companyId(10L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-100")
                .priority(CasePriority.HIGH)
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-queue/cases")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.caseReference").value("FRC-XYZ12345"))
                .andExpect(jsonPath("$.data.status").value("NEW"));
    }

    @Test
    @DisplayName("GET /cases retrieves paginated cases and returns 200 OK")
    void testGetCases() throws Exception {
        InvestigationCaseDto dto = InvestigationCaseDto.builder()
                .id(1L)
                .caseReference("FRC-1111")
                .companyId(10L)
                .status(CaseStatus.NEW)
                .build();

        when(queueService.getCases(any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(dto), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/admin/referral-fraud-queue/cases?companyId=10&status=NEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].caseReference").value("FRC-1111"));
    }

    @Test
    @DisplayName("GET /cases/{caseRef} retrieves case detail and returns 200 OK")
    void testGetCaseDetail() throws Exception {
        InvestigationCaseDetailDto detail = InvestigationCaseDetailDto.builder()
                .investigationCase(InvestigationCaseDto.builder().caseReference("FRC-DETAIL").build())
                .alerts(List.of(CaseAlertDto.builder().alertReference("FCA-01").build()))
                .notes(List.of(CaseNoteDto.builder().content("Note 1").build()))
                .decisions(List.of())
                .enforcementActions(List.of())
                .build();

        when(queueService.getCaseDetail(any(), any(), eq("FRC-DETAIL"))).thenReturn(detail);

        mockMvc.perform(get("/api/v1/admin/referral-fraud-queue/cases/FRC-DETAIL?companyId=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.investigationCase.caseReference").value("FRC-DETAIL"))
                .andExpect(jsonPath("$.data.alerts[0].alertReference").value("FCA-01"));
    }

    @Test
    @DisplayName("POST /cases/{caseRef}/assign assigns case successfully")
    void testAssignCase() throws Exception {
        InvestigationCaseDto dto = InvestigationCaseDto.builder()
                .caseReference("FRC-ASSIGN")
                .assignedToUserId(5L)
                .status(CaseStatus.ASSIGNED)
                .build();

        when(queueService.assignCase(any(), any(), eq("FRC-ASSIGN"), any())).thenReturn(dto);

        AssignCaseRequest req = AssignCaseRequest.builder().assignedToUserId(5L).build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-queue/cases/FRC-ASSIGN/assign?companyId=10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignedToUserId").value(5))
                .andExpect(jsonPath("$.data.status").value("ASSIGNED"));
    }

    @Test
    @DisplayName("POST /cases/{caseRef}/decisions records resolution decision")
    void testRecordDecision() throws Exception {
        CaseDecisionDto dto = CaseDecisionDto.builder()
                .decisionReference("FCD-8888")
                .decisionType(DecisionType.FALSE_POSITIVE)
                .rationale("Verified benign household activity")
                .decidedAt(LocalDateTime.now())
                .build();

        when(queueService.recordDecision(any(), any(), eq("FRC-DECIDE"), any())).thenReturn(dto);

        RecordDecisionRequest req = RecordDecisionRequest.builder()
                .decisionType(DecisionType.FALSE_POSITIVE)
                .rationale("Verified benign household activity")
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-queue/cases/FRC-DECIDE/decisions?companyId=10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.decisionReference").value("FCD-8888"))
                .andExpect(jsonPath("$.data.decisionType").value("FALSE_POSITIVE"));
    }

    @Test
    @DisplayName("POST /cases/{caseRef}/enforcements proposes enforcement action")
    void testProposeEnforcement() throws Exception {
        EnforcementActionDto dto = EnforcementActionDto.builder()
                .actionReference("FEA-PROPOSE")
                .actionType(EnforcementActionType.SUSPEND_REFERRAL_PRIVILEGES)
                .status(EnforcementStatus.PENDING_APPROVAL)
                .build();

        when(queueService.proposeEnforcement(any(), any(), eq("FRC-ENF"), any())).thenReturn(dto);

        ProposeEnforcementRequest req = ProposeEnforcementRequest.builder()
                .actionType(EnforcementActionType.SUSPEND_REFERRAL_PRIVILEGES)
                .targetId("USER-100")
                .policyBasis("Terms 5.1")
                .justification("Collusion ring participant")
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-queue/cases/FRC-ENF/enforcements?companyId=10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actionReference").value("FEA-PROPOSE"))
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"));
    }

    @Test
    @DisplayName("POST /enforcements/{actionRef}/approve approves enforcement action")
    void testApproveEnforcement() throws Exception {
        EnforcementActionDto dto = EnforcementActionDto.builder()
                .actionReference("FEA-APPROVE")
                .actionType(EnforcementActionType.SUSPEND_REFERRAL_PRIVILEGES)
                .status(EnforcementStatus.EXECUTED)
                .build();

        when(queueService.approveEnforcement(any(), any(), eq("FEA-APPROVE"), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/admin/referral-fraud-queue/enforcements/FEA-APPROVE/approve?companyId=10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actionReference").value("FEA-APPROVE"))
                .andExpect(jsonPath("$.data.status").value("EXECUTED"));
    }

    @Test
    @DisplayName("GET /metrics returns queue telemetry metrics")
    void testGetMetrics() throws Exception {
        FraudQueueMetricsDto metrics = FraudQueueMetricsDto.builder()
                .totalCases(12L)
                .openCases(8L)
                .resolvedCases(4L)
                .criticalPriorityCases(2L)
                .pendingEnforcementApprovals(1L)
                .build();

        when(queueService.getMetrics(any(), any())).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/admin/referral-fraud-queue/metrics?companyId=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCases").value(12))
                .andExpect(jsonPath("$.data.openCases").value(8))
                .andExpect(jsonPath("$.data.pendingEnforcementApprovals").value(1));
    }
}

