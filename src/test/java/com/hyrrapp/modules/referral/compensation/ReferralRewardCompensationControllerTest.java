package com.hyrrapp.modules.referral.compensation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.referral.compensation.controller.ReferralRewardCompensationController;
import com.hyrrapp.modules.referral.compensation.dto.*;
import com.hyrrapp.modules.referral.compensation.enums.CompensationImpactDecisionOutcome;
import com.hyrrapp.modules.referral.compensation.enums.CompensationTriggerType;
import com.hyrrapp.modules.referral.compensation.enums.TerminationCompensationStatus;
import com.hyrrapp.modules.referral.compensation.service.ReferralRewardCompensationService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ReferralRewardCompensationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ReferralRewardCompensationService compensationService;

    @InjectMocks
    private ReferralRewardCompensationController compensationController;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Long companyId = 100L;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(compensationController)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("Controller: evaluateFinancialImpact returns HTTP 200 with forecast")
    void testEvaluateFinancialImpact() throws Exception {
        EvaluateCompensationImpactRequest req = EvaluateCompensationImpactRequest.builder()
                .earlyTerminationId(1L)
                .build();

        CompensationDecisionResultDto result = CompensationDecisionResultDto.builder()
                .compensationReference("DRY-RUN-1")
                .companyId(companyId)
                .decisionOutcome(CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED)
                .status(TerminationCompensationStatus.PROCESSED)
                .grossAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .budgetRestored(true)
                .restoredBudgetAmount(new BigDecimal("1000.00"))
                .build();

        when(compensationService.evaluateFinancialImpact(eq(companyId), any(), any()))
                .thenReturn(result);

        mockMvc.perform(post("/api/v1/referral-compensation/evaluate")
                        .param("companyId", companyId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.decisionOutcome").value("COMPENSATING_JOURNAL_POSTED"))
                .andExpect(jsonPath("$.data.budgetRestored").value(true));
    }

    @Test
    @DisplayName("Controller: processCompensation returns HTTP 200 with result")
    void testProcessCompensation() throws Exception {
        ProcessEarlyTerminationCompensationRequest req = ProcessEarlyTerminationCompensationRequest.builder()
                .earlyTerminationId(1L)
                .triggerType(CompensationTriggerType.EARLY_TERMINATION)
                .reason("Resignation within 30 days")
                .build();

        CompensationDecisionResultDto result = CompensationDecisionResultDto.builder()
                .compensationReference("COMP-REC-100")
                .companyId(companyId)
                .decisionOutcome(CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED)
                .status(TerminationCompensationStatus.PROCESSED)
                .grossAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .budgetRestored(true)
                .restoredBudgetAmount(new BigDecimal("1000.00"))
                .compensatingJournalNumber("JRN-REV-100")
                .build();

        when(compensationService.processEarlyTerminationCompensation(eq(companyId), any(), any()))
                .thenReturn(result);

        mockMvc.perform(post("/api/v1/referral-compensation/process")
                        .param("companyId", companyId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.compensationReference").value("COMP-REC-100"))
                .andExpect(jsonPath("$.data.compensatingJournalNumber").value("JRN-REV-100"));
    }

    @Test
    @DisplayName("Controller: processBatchTerminations returns HTTP 200 with summary")
    void testProcessBatchTerminations() throws Exception {
        BatchCompensationExecutionSummaryDto summary = BatchCompensationExecutionSummaryDto.builder()
                .batchExecutionId("BATCH-100")
                .totalDiscovered(5)
                .totalEvaluated(5)
                .totalCompensated(5)
                .totalFailed(0)
                .startedAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .build();

        when(compensationService.processBatchVerifiedEarlyTerminations(eq(50), nullable(org.springframework.security.core.Authentication.class)))
                .thenReturn(summary);

        mockMvc.perform(post("/api/v1/referral-compensation/batch-process")
                        .param("limit", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalDiscovered").value(5))
                .andExpect(jsonPath("$.data.totalCompensated").value(5));
    }

    @Test
    @DisplayName("Controller: getRecordByReference returns HTTP 200")
    void testGetRecordByReference() throws Exception {
        CompensationDecisionResultDto result = CompensationDecisionResultDto.builder()
                .compensationReference("COMP-REC-100")
                .companyId(companyId)
                .decisionOutcome(CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED)
                .status(TerminationCompensationStatus.PROCESSED)
                .build();

        when(compensationService.getCompensationRecordByReference(eq(companyId), eq("COMP-REC-100"), any()))
                .thenReturn(result);

        mockMvc.perform(get("/api/v1/referral-compensation/records/COMP-REC-100")
                        .param("companyId", companyId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.compensationReference").value("COMP-REC-100"));
    }

    @Test
    @DisplayName("Controller: getRecordByPayableId returns HTTP 200")
    void testGetRecordByPayableId() throws Exception {
        CompensationDecisionResultDto result = CompensationDecisionResultDto.builder()
                .compensationReference("COMP-REC-100")
                .payableId(400L)
                .companyId(companyId)
                .decisionOutcome(CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED)
                .status(TerminationCompensationStatus.PROCESSED)
                .build();

        when(compensationService.getCompensationRecordByPayableId(eq(companyId), eq(400L), any()))
                .thenReturn(result);

        mockMvc.perform(get("/api/v1/referral-compensation/records/by-payable/400")
                        .param("companyId", companyId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.payableId").value(400));
    }

    @Test
    @DisplayName("Controller: searchRecords returns HTTP 200 with page")
    void testSearchRecords() throws Exception {
        CompensationDecisionResultDto item = CompensationDecisionResultDto.builder()
                .compensationReference("COMP-REC-100")
                .companyId(companyId)
                .build();

        when(compensationService.searchCompensationRecords(eq(companyId), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/referral-compensation/records")
                        .param("companyId", companyId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].compensationReference").value("COMP-REC-100"));
    }
}

