package com.hyrrapp.modules.referral.superadmin.financial.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.superadmin.financial.dto.*;
import com.hyrrapp.modules.referral.superadmin.financial.service.SuperAdminReferralFinancialService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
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
@DisplayName("Module 86: Super Admin Referral Financial Controller Tests")
class SuperAdminReferralFinancialControllerTest {

    @Mock
    private SuperAdminReferralFinancialService financialService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        SuperAdminReferralFinancialController controller = new SuperAdminReferralFinancialController(financialService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("Security Annotation Verification: Controller requires Super Admin or financial reconciliation authorities")
    void verifySecurityAnnotation() {
        PreAuthorize annotation = SuperAdminReferralFinancialController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).contains("hasRole('SUPER_ADMIN')");
        assertThat(annotation.value()).contains("FINANCIAL_RECONCILIATION_VIEW");
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/financial/overview returns 200 OK with platform overview")
    void testGetPlatformOverview() throws Exception {
        PlatformFinancialOverviewDto overview = PlatformFinancialOverviewDto.builder()
                .totalCreditsIssued(new BigDecimal("100000.00"))
                .periodCreditsIssued(new BigDecimal("25000.00"))
                .totalCreditsConsumed(new BigDecimal("30000.00"))
                .currentAvailableBalance(new BigDecimal("70000.00"))
                .currentReservedBalance(new BigDecimal("15000.00"))
                .outstandingIssuedExposure(new BigDecimal("85000.00"))
                .unit("HC")
                .monetary(false)
                .preset("LAST_30_DAYS")
                .generatedAt(LocalDateTime.now())
                .build();

        when(financialService.getPlatformOverview(eq("LAST_30_DAYS"), any(), any())).thenReturn(overview);

        mockMvc.perform(get("/api/v1/superadmin/referrals/financial/overview")
                        .param("preset", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.unit").value("HC"))
                .andExpect(jsonPath("$.data.totalCreditsIssued").value(100000.00))
                .andExpect(jsonPath("$.data.outstandingIssuedExposure").value(85000.00));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/financial/exposure returns 200 OK with exposure breakdown")
    void testGetCreditExposureBreakdown() throws Exception {
        CreditExposureBreakdownDto exposure = CreditExposureBreakdownDto.builder()
                .promisedPendingObligations(new BigDecimal("5000.00"))
                .issuedAvailableExposure(new BigDecimal("60000.00"))
                .issuedReservedExposure(new BigDecimal("10000.00"))
                .totalIssuedExposure(new BigDecimal("70000.00"))
                .historicalConsumed(new BigDecimal("25000.00"))
                .unit("HC")
                .accountingNotice("Hirr Credits (HC) are internal platform utility points")
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(financialService.getCreditExposureBreakdown()).thenReturn(exposure);

        mockMvc.perform(get("/api/v1/superadmin/referrals/financial/exposure"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalIssuedExposure").value(70000.00))
                .andExpect(jsonPath("$.data.unit").value("HC"))
                .andExpect(jsonPath("$.data.accountingNotice").exists());
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/financial/tenants returns 200 OK with paginated tenant breakdown")
    void testGetTenantSummaries() throws Exception {
        TenantCreditSummaryDto tenant = TenantCreditSummaryDto.builder()
                .companyId(101L)
                .companyName("Acme Corp")
                .periodCreditsIssued(new BigDecimal("5000.00"))
                .periodCreditsConsumed(new BigDecimal("1000.00"))
                .currentAvailableBalance(new BigDecimal("4000.00"))
                .campaignAllocatedBudget(new BigDecimal("10000.00"))
                .reconciliationStatus("RECONCILED")
                .unresolvedExceptionCount(0)
                .build();

        PageImpl<TenantCreditSummaryDto> page = new PageImpl<>(List.of(tenant), PageRequest.of(0, 10), 1);
        when(financialService.getTenantSummaries(any(), any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/superadmin/referrals/financial/tenants")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].companyId").value(101))
                .andExpect(jsonPath("$.data.content[0].companyName").value("Acme Corp"))
                .andExpect(jsonPath("$.data.content[0].reconciliationStatus").value("RECONCILED"));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/financial/tenants/{companyId} returns 200 OK with tenant detail")
    void testGetTenantDetail() throws Exception {
        TenantCreditSummaryDto tenant = TenantCreditSummaryDto.builder()
                .companyId(101L)
                .companyName("Acme Corp")
                .currentAvailableBalance(new BigDecimal("4000.00"))
                .campaignAllocatedBudget(new BigDecimal("10000.00"))
                .build();

        when(financialService.getTenantDetail(eq(101L), any(), any())).thenReturn(tenant);

        mockMvc.perform(get("/api/v1/superadmin/referrals/financial/tenants/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(101))
                .andExpect(jsonPath("$.data.companyName").value("Acme Corp"));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/financial/campaigns returns 200 OK with allocations")
    void testGetCampaignAllocations() throws Exception {
        CampaignAllocationSummaryDto campaign = CampaignAllocationSummaryDto.builder()
                .campaignId(201L)
                .campaignName("Summer Engineering Bounty")
                .companyId(101L)
                .companyName("Acme Corp")
                .allocatedBudget(new BigDecimal("5000.00"))
                .availableBudget(new BigDecimal("3500.00"))
                .budgetStatus("ACTIVE")
                .build();

        PageImpl<CampaignAllocationSummaryDto> page = new PageImpl<>(List.of(campaign), PageRequest.of(0, 10), 1);
        when(financialService.getCampaignAllocations(any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/superadmin/referrals/financial/campaigns")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].campaignId").value(201))
                .andExpect(jsonPath("$.data.content[0].campaignName").value("Summer Engineering Bounty"));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/financial/reconciliation/summary returns 200 OK")
    void testGetLatestReconciliationSummary() throws Exception {
        FinancialReconciliationSummaryDto summary = FinancialReconciliationSummaryDto.builder()
                .latestRunReference("HCRR-ABC12345")
                .latestRunStatus("COMPLETED")
                .openFindingsCount(0)
                .resolvedFindingsCount(2)
                .totalDiscrepantCreditsDelta(BigDecimal.ZERO)
                .requiresAttention(false)
                .build();

        when(financialService.getLatestReconciliationSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/superadmin/referrals/financial/reconciliation/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.latestRunReference").value("HCRR-ABC12345"))
                .andExpect(jsonPath("$.data.requiresAttention").value(false));
    }

    @Test
    @DisplayName("POST /api/v1/superadmin/referrals/financial/reconciliation/execute runs read-only verification")
    void testExecuteReadOnlyReconciliation() throws Exception {
        FinancialReconciliationRunDto runDto = FinancialReconciliationRunDto.builder()
                .id(1L)
                .runReference("HCRR-NEW-001")
                .triggerMode("MANUAL")
                .scopeType("ALL")
                .walletsScanned(15)
                .inconsistenciesDetected(0)
                .executionStatus("COMPLETED")
                .build();

        when(financialService.executeReadOnlyReconciliation(any(), any())).thenReturn(runDto);

        ExecuteFinancialReconciliationRequest request = ExecuteFinancialReconciliationRequest.builder()
                .scope("ALL")
                .triggerReason("Super Admin manual inspection")
                .build();

        mockMvc.perform(post("/api/v1/superadmin/referrals/financial/reconciliation/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.runReference").value("HCRR-NEW-001"))
                .andExpect(jsonPath("$.data.executionStatus").value("COMPLETED"));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/financial/drilldown/transactions returns 200 OK with transactions")
    void testGetTransactionDrilldown() throws Exception {
        FinancialDrilldownTransactionDto tx = FinancialDrilldownTransactionDto.builder()
                .transactionId(901L)
                .transactionReference("TX-901")
                .companyId(101L)
                .companyName("Acme Corp")
                .transactionType("REFERRAL_CREDIT_AWARD")
                .quantity(new BigDecimal("300.00"))
                .status("COMMITTED")
                .build();

        PageImpl<FinancialDrilldownTransactionDto> page = new PageImpl<>(List.of(tx), PageRequest.of(0, 10), 1);
        when(financialService.getTransactionDrilldown(any(), any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/superadmin/referrals/financial/drilldown/transactions")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].transactionId").value(901))
                .andExpect(jsonPath("$.data.content[0].status").value("COMMITTED"));
    }
}

