package com.hyrrapp.modules.referral.reconciliation;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.reconciliation.controller.BudgetReconciliationController;
import com.hyrrapp.modules.referral.reconciliation.dto.*;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyCategory;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyInvestigationStatus;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancySeverity;
import com.hyrrapp.modules.referral.reconciliation.enums.ReconciliationRunStatus;
import com.hyrrapp.modules.referral.reconciliation.service.BudgetReconciliationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 43: Budget Reconciliation Controller Tests")
class BudgetReconciliationControllerTest {

    @Mock
    private BudgetReconciliationService reconciliationService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private BudgetReconciliationController controller;

    private Long companyId;

    @BeforeEach
    void setUp() {
        companyId = 10L;
    }

    @Test
    @DisplayName("POST initiateReconciliation: Starts reconciliation run")
    void testInitiateReconciliation() {
        InitiateReconciliationRequest request = InitiateReconciliationRequest.builder()
                .dryRun(false)
                .notes("Monthly audit scan")
                .build();

        ReconciliationRunDto runDto = ReconciliationRunDto.builder()
                .id(1L)
                .reconciliationReference("RECON-001")
                .companyId(companyId)
                .status(ReconciliationRunStatus.COMPLETED)
                .discrepanciesDetected(0)
                .recordsExamined(12)
                .build();

        when(reconciliationService.initiateReconciliation(eq(companyId), any(InitiateReconciliationRequest.class), eq(authentication)))
                .thenReturn(runDto);

        ResponseEntity<ApiResponse<ReconciliationRunDto>> response = controller.initiateReconciliation(companyId, request, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("RECON-001", response.getBody().getData().getReconciliationReference());
    }

    @Test
    @DisplayName("GET getReconciliationRun: Retrieves single run by ID")
    void testGetReconciliationRun() {
        ReconciliationRunDto runDto = ReconciliationRunDto.builder()
                .id(5L)
                .reconciliationReference("RECON-005")
                .companyId(companyId)
                .status(ReconciliationRunStatus.COMPLETED)
                .build();

        when(reconciliationService.getReconciliationRun(companyId, 5L, authentication)).thenReturn(runDto);

        ResponseEntity<ApiResponse<ReconciliationRunDto>> response = controller.getReconciliationRun(companyId, 5L, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("RECON-005", response.getBody().getData().getReconciliationReference());
    }

    @Test
    @DisplayName("GET getDiscrepancies: Returns paginated discrepancies")
    void testGetDiscrepancies() {
        ReferralBudgetDiscrepancyDto d = ReferralBudgetDiscrepancyDto.builder()
                .id(1L)
                .discrepancyReference("DISC-001")
                .category(DiscrepancyCategory.CAMPAIGN_AVAILABLE_BUDGET_MISMATCH)
                .severity(DiscrepancySeverity.HIGH)
                .differenceAmount(new BigDecimal("250.00"))
                .currency("USD")
                .investigationStatus(DiscrepancyInvestigationStatus.OPEN)
                .build();

        Page<ReferralBudgetDiscrepancyDto> page = new PageImpl<>(List.of(d));
        Pageable pageable = PageRequest.of(0, 10);

        when(reconciliationService.getDiscrepancies(eq(companyId), isNull(), isNull(), eq(pageable), eq(authentication)))
                .thenReturn(page);

        ResponseEntity<ApiResponse<Page<ReferralBudgetDiscrepancyDto>>> response =
                controller.getDiscrepancies(companyId, null, null, pageable, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getData().getTotalElements());
    }

    @Test
    @DisplayName("PATCH updateDiscrepancyStatus: Updates status and resolution reason")
    void testUpdateDiscrepancyStatus() {
        DiscrepancyInvestigationRequest request = DiscrepancyInvestigationRequest.builder()
                .status(DiscrepancyInvestigationStatus.RESOLVED)
                .resolutionReason("Timing delay resolved by settlement webhook")
                .build();

        ReferralBudgetDiscrepancyDto updated = ReferralBudgetDiscrepancyDto.builder()
                .id(1L)
                .investigationStatus(DiscrepancyInvestigationStatus.RESOLVED)
                .resolutionReason("Timing delay resolved by settlement webhook")
                .build();

        when(reconciliationService.updateDiscrepancyStatus(companyId, 1L, request, authentication))
                .thenReturn(updated);

        ResponseEntity<ApiResponse<ReferralBudgetDiscrepancyDto>> response =
                controller.updateDiscrepancyStatus(companyId, 1L, request, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(DiscrepancyInvestigationStatus.RESOLVED, response.getBody().getData().getInvestigationStatus());
    }

    @Test
    @DisplayName("GET getReconciliationSummary: Returns executive summary")
    void testGetReconciliationSummary() {
        ReconciliationSummaryDto summary = ReconciliationSummaryDto.builder()
                .companyId(companyId)
                .totalRuns(4L)
                .openDiscrepanciesCount(1L)
                .latestRunStatus(ReconciliationRunStatus.COMPLETED_WITH_DISCREPANCIES)
                .build();

        when(reconciliationService.getReconciliationSummary(companyId, authentication)).thenReturn(summary);

        ResponseEntity<ApiResponse<ReconciliationSummaryDto>> response = controller.getReconciliationSummary(companyId, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(4L, response.getBody().getData().getTotalRuns());
        assertEquals(1L, response.getBody().getData().getOpenDiscrepanciesCount());
    }
}

