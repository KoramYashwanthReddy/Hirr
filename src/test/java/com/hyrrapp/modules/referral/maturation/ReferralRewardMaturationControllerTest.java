package com.hyrrapp.modules.referral.maturation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.referral.maturation.controller.ReferralRewardMaturationController;
import com.hyrrapp.modules.referral.maturation.dto.*;
import com.hyrrapp.modules.referral.maturation.enums.DeadlineConvention;
import com.hyrrapp.modules.referral.maturation.enums.MaturationRecordStatus;
import com.hyrrapp.modules.referral.maturation.enums.RetentionPolicyStatus;
import com.hyrrapp.modules.referral.maturation.service.ReferralRewardMaturationService;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReferralRewardMaturationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ReferralRewardMaturationService maturationService;

    @InjectMocks
    private ReferralRewardMaturationController controller;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("1. POST /api/v1/companies/{companyId}/referral/maturation/policies creates retention policy")
    void testCreateRetentionPolicyEndpoint() throws Exception {
        CreateRetentionPolicyRequest request = CreateRetentionPolicyRequest.builder()
                .policyCode("RET-90-TECH")
                .policyName("Tech 90 Day Policy")
                .retentionDays(90)
                .requiresJoiningConfirmation(true)
                .disqualifyOnEarlyTermination(true)
                .deadlineConvention(DeadlineConvention.END_OF_DAY)
                .timeZone("UTC")
                .build();

        RetentionPolicyDto responseDto = RetentionPolicyDto.builder()
                .id(1L)
                .policyCode("RET-90-TECH")
                .policyName("Tech 90 Day Policy")
                .companyId(100L)
                .retentionDays(90)
                .versionNumber(1)
                .status(RetentionPolicyStatus.ACTIVE)
                .build();

        when(maturationService.createRetentionPolicy(eq(100L), any(), any())).thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/companies/100/referral/maturation/policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.policyCode").value("RET-90-TECH"))
                .andExpect(jsonPath("$.data.retentionDays").value(90));
    }

    @Test
    @DisplayName("2. GET /api/v1/companies/{companyId}/referral/maturation/policies/effective retrieves effective policy")
    void testGetEffectivePolicyEndpoint() throws Exception {
        RetentionPolicyDto responseDto = RetentionPolicyDto.builder()
                .id(1L)
                .policyCode("STANDARD_90_DAY")
                .retentionDays(90)
                .status(RetentionPolicyStatus.ACTIVE)
                .build();

        when(maturationService.getEffectiveRetentionPolicy(eq(100L), any())).thenReturn(responseDto);

        mockMvc.perform(get("/api/v1/companies/100/referral/maturation/policies/effective")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyCode").value("STANDARD_90_DAY"))
                .andExpect(jsonPath("$.data.retentionDays").value(90));
    }

    @Test
    @DisplayName("3. POST /api/v1/companies/{companyId}/referral/maturation/payables/{payableId}/evaluate evaluates maturation")
    void testEvaluatePayableMaturationEndpoint() throws Exception {
        RewardMaturationEvaluationResultDto responseDto = RewardMaturationEvaluationResultDto.builder()
                .payableId(400L)
                .companyId(100L)
                .matured(true)
                .maturationReference("MAT-REC-ABC")
                .retentionStartDate(LocalDate.now().minusDays(100))
                .retentionDays(90)
                .maturationDeadline(LocalDateTime.now().minusDays(10))
                .maturedAmount(new BigDecimal("1000.00"))
                .status(MaturationRecordStatus.MATURED)
                .build();

        when(maturationService.evaluatePayableMaturation(eq(100L), eq(400L), any(), any())).thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/companies/100/referral/maturation/payables/400/evaluate")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.payableId").value(400))
                .andExpect(jsonPath("$.data.matured").value(true))
                .andExpect(jsonPath("$.data.maturationReference").value("MAT-REC-ABC"));
    }

    @Test
    @DisplayName("4. POST /api/v1/companies/{companyId}/referral/maturation/evaluate-batch evaluates company batch")
    void testEvaluateCompanyBatchEndpoint() throws Exception {
        BatchMaturationExecutionSummaryDto summary = BatchMaturationExecutionSummaryDto.builder()
                .batchExecutionId("BATCH-CO-100-1")
                .totalDiscovered(2)
                .totalEvaluated(2)
                .totalMatured(2)
                .totalFailed(0)
                .build();

        when(maturationService.evaluateCompanyOverdueMaturationBatch(eq(100L), anyInt(), any())).thenReturn(summary);

        mockMvc.perform(post("/api/v1/companies/100/referral/maturation/evaluate-batch?batchLimit=20")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalDiscovered").value(2))
                .andExpect(jsonPath("$.data.totalMatured").value(2));
    }

    @Test
    @DisplayName("5. GET /api/v1/companies/{companyId}/referral/maturation/records searches maturation records")
    void testSearchMaturationRecordsEndpoint() throws Exception {
        RewardMaturationEvaluationResultDto responseDto = RewardMaturationEvaluationResultDto.builder()
                .payableId(400L)
                .companyId(100L)
                .matured(true)
                .maturationReference("MAT-REC-ABC")
                .status(MaturationRecordStatus.MATURED)
                .build();

        when(maturationService.getMaturationRecords(eq(100L), any(), any()))
                .thenReturn(new PageImpl<>(List.of(responseDto), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/companies/100/referral/maturation/records")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].maturationReference").value("MAT-REC-ABC"));
    }
}

