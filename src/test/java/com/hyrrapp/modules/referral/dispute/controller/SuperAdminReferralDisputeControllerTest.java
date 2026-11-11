package com.hyrrapp.modules.referral.dispute.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dispute.dto.*;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus;
import com.hyrrapp.modules.referral.dispute.enums.DisputeCategory;
import com.hyrrapp.modules.referral.dispute.enums.DisputeResolutionOutcome;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import com.hyrrapp.modules.referral.dispute.service.ReferralCreditAdjustmentService;
import com.hyrrapp.modules.referral.dispute.service.ReferralDisputeService;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 87: Super Admin Referral Dispute Controller Tests")
class SuperAdminReferralDisputeControllerTest {

    @Mock
    private ReferralDisputeService disputeService;
    @Mock
    private ReferralCreditAdjustmentService creditAdjustmentService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        SuperAdminReferralDisputeController controller =
                new SuperAdminReferralDisputeController(disputeService, creditAdjustmentService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("Class security enforces SUPER_ADMIN or REFERRAL_DISPUTE_INVESTIGATE authority")
    void shouldEnforceSecurityAnnotations() {
        PreAuthorize classAuth = SuperAdminReferralDisputeController.class.getAnnotation(PreAuthorize.class);
        assertThat(classAuth).isNotNull();
        assertThat(classAuth.value()).contains("hasRole('SUPER_ADMIN')");
        assertThat(classAuth.value()).contains("hasAuthority('REFERRAL_DISPUTE_INVESTIGATE')");
    }

    @Test
    @DisplayName("Execute adjustment endpoint has specific elevated authorization annotation")
    void shouldEnforceAdjustmentExecutionAuthority() throws NoSuchMethodException {
        Method method = SuperAdminReferralDisputeController.class.getMethod("executeAdjustment", String.class, ExecuteAdjustmentRequest.class, org.springframework.security.core.Authentication.class);
        PreAuthorize methodAuth = method.getAnnotation(PreAuthorize.class);
        assertThat(methodAuth).isNotNull();
        assertThat(methodAuth.value()).contains("REFERRAL_CREDIT_ADJUST");
    }

    @Test
    @DisplayName("GET /metrics returns 200 with dispute metrics")
    void shouldReturnDisputeMetrics() throws Exception {
        DisputeMetricsDto metrics = DisputeMetricsDto.builder()
                .totalDisputes(25L)
                .underReviewCount(5L)
                .resolvedCount(18L)
                .pendingAdjustmentsCount(3L)
                .totalAdjustedCredits(new BigDecimal("1500.00"))
                .build();

        when(disputeService.getDisputeMetrics(any())).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/superadmin/referrals/disputes/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalDisputes").value(25))
                .andExpect(jsonPath("$.data.underReviewCount").value(5))
                .andExpect(jsonPath("$.data.totalAdjustedCredits").value(1500.00));
    }

    @Test
    @DisplayName("GET /queue returns 200 with paginated queue results")
    void shouldReturnDisputesQueue() throws Exception {
        ReferralDisputeSummaryDto summary = ReferralDisputeSummaryDto.builder()
                .id(1L)
                .disputeReference("DSP-12345")
                .status(DisputeStatus.UNDER_REVIEW)
                .disputeCategory(DisputeCategory.REWARD_NOT_RECEIVED)
                .referralSubmissionId(100L)
                .companyId(5L)
                .build();

        when(disputeService.searchSuperAdminQueue(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(summary), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/superadmin/referrals/disputes/queue?status=UNDER_REVIEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].disputeReference").value("DSP-12345"))
                .andExpect(jsonPath("$.data.content[0].status").value("UNDER_REVIEW"));
    }

    @Test
    @DisplayName("GET /{disputeReference} returns 200 with detail")
    void shouldReturnDisputeDetail() throws Exception {
        ReferralDisputeDetailDto detail = ReferralDisputeDetailDto.builder()
                .id(1L)
                .disputeReference("DSP-DETAIL-01")
                .status(DisputeStatus.UNDER_REVIEW)
                .disputeReason("Missing reward credits")
                .build();

        when(disputeService.getDisputeDetail(eq("DSP-DETAIL-01"), any())).thenReturn(detail);

        mockMvc.perform(get("/api/v1/superadmin/referrals/disputes/DSP-DETAIL-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.disputeReference").value("DSP-DETAIL-01"));
    }

    @Test
    @DisplayName("POST /{disputeReference}/resolve returns 200 with resolved detail")
    void shouldResolveDispute() throws Exception {
        ResolveDisputeRequest req = ResolveDisputeRequest.builder()
                .outcome(DisputeResolutionOutcome.REWARD_ELIGIBLE_UNISSUED)
                .rationale("Valid referral confirmed")
                .adjustmentRequired(true)
                .build();

        ReferralDisputeDetailDto resolved = ReferralDisputeDetailDto.builder()
                .disputeReference("DSP-RESOLVE")
                .status(DisputeStatus.RESOLVED)
                .resolutionOutcome(DisputeResolutionOutcome.REWARD_ELIGIBLE_UNISSUED)
                .build();

        when(disputeService.resolveDispute(eq("DSP-RESOLVE"), any(), any())).thenReturn(resolved);

        mockMvc.perform(post("/api/v1/superadmin/referrals/disputes/DSP-RESOLVE/resolve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));
    }

    @Test
    @DisplayName("POST /adjustments/{adjustmentReference}/execute returns 200 with committed ledger reference")
    void shouldExecuteCreditAdjustment() throws Exception {
        CreditAdjustmentDto executed = CreditAdjustmentDto.builder()
                .adjustmentReference("ADJ-EXEC-01")
                .status(CreditAdjustmentStatus.EXECUTED)
                .ledgerTransactionReference("CTX-M87-COMMITTED")
                .build();

        when(creditAdjustmentService.executeAdjustment(eq("ADJ-EXEC-01"), any(), any())).thenReturn(executed);

        mockMvc.perform(post("/api/v1/superadmin/referrals/disputes/adjustments/ADJ-EXEC-01/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idempotencyKey\":\"EXEC-IDEM-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("EXECUTED"))
                .andExpect(jsonPath("$.data.ledgerTransactionReference").value("CTX-M87-COMMITTED"));
    }
}

