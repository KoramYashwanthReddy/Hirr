package com.hyrrapp.modules.referral.ledger.reconciliation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.*;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.*;
import com.hyrrapp.modules.referral.ledger.reconciliation.service.ReferralLedgerReconciliationService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReferralLedgerReconciliationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ReferralLedgerReconciliationService reconciliationService;

    @InjectMocks
    private ReferralLedgerReconciliationController controller;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final Long companyId = 100L;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("Controller: initiateReconciliation returns 200 with run details")
    void testInitiateReconciliation() throws Exception {
        InitiateLedgerReconciliationRequest req = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .scope(LedgerReconciliationScope.COMPANY_SPECIFIC)
                .reconciliationType(LedgerReconciliationType.FULL_END_TO_END)
                .idempotencyKey("IDEM-REQ-1")
                .build();

        LedgerReconciliationRunDto runDto = LedgerReconciliationRunDto.builder()
                .id(1L)
                .runReference("LRUN-1001")
                .companyId(companyId)
                .status(LedgerReconciliationRunStatus.COMPLETED)
                .reconciliationType(LedgerReconciliationType.FULL_END_TO_END)
                .recordsExamined(10)
                .discrepanciesDetected(0)
                .checksPassed(10)
                .checksFailed(0)
                .createdAt(LocalDateTime.now())
                .build();

        when(reconciliationService.initiateReconciliation(any(), any())).thenReturn(runDto);

        mockMvc.perform(post("/api/v1/referral-ledger-reconciliation/runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.runReference").value("LRUN-1001"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    @DisplayName("Controller: getRunByReference returns 200")
    void testGetRunByReference() throws Exception {
        LedgerReconciliationRunDto runDto = LedgerReconciliationRunDto.builder()
                .id(1L)
                .runReference("LRUN-1001")
                .companyId(companyId)
                .status(LedgerReconciliationRunStatus.COMPLETED)
                .build();

        when(reconciliationService.getRunByReference(eq("LRUN-1001"), any())).thenReturn(runDto);

        mockMvc.perform(get("/api/v1/referral-ledger-reconciliation/runs/LRUN-1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.runReference").value("LRUN-1001"));
    }

    @Test
    @DisplayName("Controller: searchRuns returns 200 with paginated runs")
    void testSearchRuns() throws Exception {
        LedgerReconciliationRunDto runDto = LedgerReconciliationRunDto.builder()
                .id(1L)
                .runReference("LRUN-1001")
                .companyId(companyId)
                .status(LedgerReconciliationRunStatus.COMPLETED)
                .build();

        PageImpl<LedgerReconciliationRunDto> page = new PageImpl<>(List.of(runDto), PageRequest.of(0, 10), 1);
        when(reconciliationService.searchRuns(eq(companyId), any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/referral-ledger-reconciliation/runs?companyId=100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].runReference").value("LRUN-1001"));
    }

    @Test
    @DisplayName("Controller: getDiscrepancyByReference returns 200")
    void testGetDiscrepancyByReference() throws Exception {
        LedgerDiscrepancyDto discDto = LedgerDiscrepancyDto.builder()
                .id(10L)
                .discrepancyReference("LDSC-1001")
                .companyId(companyId)
                .category(LedgerDiscrepancyCategory.JOURNAL_IMBALANCE)
                .severity(LedgerDiscrepancySeverity.CRITICAL)
                .status(LedgerDiscrepancyStatus.NEWLY_DETECTED)
                .build();

        when(reconciliationService.getDiscrepancyByReference(eq("LDSC-1001"), any())).thenReturn(discDto);

        mockMvc.perform(get("/api/v1/referral-ledger-reconciliation/discrepancies/LDSC-1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.discrepancyReference").value("LDSC-1001"))
                .andExpect(jsonPath("$.data.category").value("JOURNAL_IMBALANCE"));
    }

    @Test
    @DisplayName("Controller: searchDiscrepancies returns 200 with paginated discrepancies")
    void testSearchDiscrepancies() throws Exception {
        LedgerDiscrepancyDto discDto = LedgerDiscrepancyDto.builder()
                .id(10L)
                .discrepancyReference("LDSC-1001")
                .companyId(companyId)
                .category(LedgerDiscrepancyCategory.JOURNAL_IMBALANCE)
                .severity(LedgerDiscrepancySeverity.CRITICAL)
                .status(LedgerDiscrepancyStatus.NEWLY_DETECTED)
                .build();

        PageImpl<LedgerDiscrepancyDto> page = new PageImpl<>(List.of(discDto), PageRequest.of(0, 10), 1);
        when(reconciliationService.searchDiscrepancies(eq(companyId), any(), any(), any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/referral-ledger-reconciliation/discrepancies?companyId=100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].discrepancyReference").value("LDSC-1001"));
    }

    @Test
    @DisplayName("Controller: investigateDiscrepancy returns 200 with updated discrepancy")
    void testInvestigateDiscrepancy() throws Exception {
        InvestigateDiscrepancyRequest req = InvestigateDiscrepancyRequest.builder()
                .status(LedgerDiscrepancyStatus.UNDER_INVESTIGATION)
                .investigationNotes("Notes on ledger investigation")
                .resolutionReference("JIRA-123")
                .build();

        LedgerDiscrepancyDto discDto = LedgerDiscrepancyDto.builder()
                .id(10L)
                .discrepancyReference("LDSC-1001")
                .companyId(companyId)
                .status(LedgerDiscrepancyStatus.UNDER_INVESTIGATION)
                .investigationNotes("Notes on ledger investigation")
                .build();

        when(reconciliationService.investigateDiscrepancy(eq("LDSC-1001"), any(), any())).thenReturn(discDto);

        mockMvc.perform(put("/api/v1/referral-ledger-reconciliation/discrepancies/LDSC-1001/investigate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("UNDER_INVESTIGATION"));
    }

    @Test
    @DisplayName("Controller: verifyAndResolveDiscrepancy returns 200 with RESOLVED status")
    void testVerifyAndResolveDiscrepancy() throws Exception {
        VerifyResolutionRequest req = VerifyResolutionRequest.builder()
                .notes("Reversal posted")
                .build();

        LedgerDiscrepancyDto discDto = LedgerDiscrepancyDto.builder()
                .id(10L)
                .discrepancyReference("LDSC-1001")
                .companyId(companyId)
                .status(LedgerDiscrepancyStatus.RESOLVED)
                .build();

        when(reconciliationService.verifyAndResolveDiscrepancy(eq("LDSC-1001"), any(), any())).thenReturn(discDto);

        mockMvc.perform(post("/api/v1/referral-ledger-reconciliation/discrepancies/LDSC-1001/verify-resolution")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));
    }

    @Test
    @DisplayName("Controller: generateTrialBalance returns 200 with balanced report")
    void testGenerateTrialBalance() throws Exception {
        TrialBalanceReportDto report = TrialBalanceReportDto.builder()
                .companyId(companyId)
                .currency("USD")
                .totalDebits(new BigDecimal("1000.0000"))
                .totalCredits(new BigDecimal("1000.0000"))
                .difference(BigDecimal.ZERO)
                .isBalanced(true)
                .generatedAt(LocalDateTime.now())
                .build();

        when(reconciliationService.generateTrialBalance(eq(companyId), eq("USD"), any())).thenReturn(report);

        mockMvc.perform(get("/api/v1/referral-ledger-reconciliation/trial-balance?companyId=100&currency=USD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.balanced").value(true))
                .andExpect(jsonPath("$.data.currency").value("USD"));
    }
}

