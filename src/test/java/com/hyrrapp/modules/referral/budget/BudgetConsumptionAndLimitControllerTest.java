package com.hyrrapp.modules.referral.budget;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.budget.controller.BudgetConsumptionAndLimitController;
import com.hyrrapp.modules.referral.budget.dto.*;
import com.hyrrapp.modules.referral.budget.service.BudgetConsumptionAndLimitService;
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
@DisplayName("Module 42: Budget Consumption and Limit Controller Tests")
class BudgetConsumptionAndLimitControllerTest {

    @Mock
    private BudgetConsumptionAndLimitService consumptionService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private BudgetConsumptionAndLimitController controller;

    private Long companyId;
    private Long campaignId;

    @BeforeEach
    void setUp() {
        companyId = 1L;
        campaignId = 2L;
    }

    @Test
    @DisplayName("GET financial limits: Retrieves limits for company")
    void testGetCompanyFinancialLimits() {
        ReferralFinancialLimitsDto dto = ReferralFinancialLimitsDto.builder()
                .companyId(companyId)
                .currency("USD")
                .maxMonthlySpend(new BigDecimal("10000.00"))
                .currentMonthlySpend(new BigDecimal("2500.00"))
                .isFinancialLocked(false)
                .build();

        when(consumptionService.getFinancialLimits(eq(companyId), isNull(), eq(authentication))).thenReturn(dto);

        ResponseEntity<ApiResponse<ReferralFinancialLimitsDto>> response =
                controller.getCompanyFinancialLimits(companyId, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("USD", response.getBody().getData().getCurrency());
        assertEquals(new BigDecimal("10000.00"), response.getBody().getData().getMaxMonthlySpend());
    }

    @Test
    @DisplayName("PUT configure financial limits: Updates company limits")
    void testConfigureCompanyFinancialLimits() {
        ConfigureFinancialLimitsRequest request = ConfigureFinancialLimitsRequest.builder()
                .currency("USD")
                .maxMonthlySpend(new BigDecimal("15000.00"))
                .maxIndividualReservation(new BigDecimal("3000.00"))
                .maxOutstandingReservationsAmount(new BigDecimal("8000.00"))
                .build();

        ReferralFinancialLimitsDto updated = ReferralFinancialLimitsDto.builder()
                .companyId(companyId)
                .currency("USD")
                .maxMonthlySpend(new BigDecimal("15000.00"))
                .maxIndividualReservation(new BigDecimal("3000.00"))
                .build();

        when(consumptionService.configureFinancialLimits(eq(companyId), isNull(), eq(request), eq(authentication)))
                .thenReturn(updated);

        ResponseEntity<ApiResponse<ReferralFinancialLimitsDto>> response =
                controller.configureCompanyFinancialLimits(companyId, request, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(new BigDecimal("15000.00"), response.getBody().getData().getMaxMonthlySpend());
    }

    @Test
    @DisplayName("POST financial lock: Engages lock on company financial operations")
    void testSetCompanyFinancialLock() {
        FinancialLockRequest request = FinancialLockRequest.builder()
                .locked(true)
                .reason("Fraud investigation")
                .build();

        ReferralFinancialLimitsDto lockedDto = ReferralFinancialLimitsDto.builder()
                .companyId(companyId)
                .isFinancialLocked(true)
                .financialLockReason("Fraud investigation")
                .build();

        when(consumptionService.setFinancialLock(eq(companyId), isNull(), eq(request), eq(authentication)))
                .thenReturn(lockedDto);

        ResponseEntity<ApiResponse<ReferralFinancialLimitsDto>> response =
                controller.setCompanyFinancialLock(companyId, request, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().getData().isFinancialLocked());
    }

    @Test
    @DisplayName("POST expire-stale: Triggers expiration of stale reservations")
    void testExpireStaleReservations() {
        ExpiredReservationsSummaryDto summary = ExpiredReservationsSummaryDto.builder()
                .expiredCount(3)
                .totalAmountReleased(new BigDecimal("3500.00"))
                .currency("USD")
                .expiredReservationReferences(List.of("RES-1", "RES-2", "RES-3"))
                .build();

        when(consumptionService.expireStaleReservations(eq(companyId), eq(authentication)))
                .thenReturn(summary);

        ResponseEntity<ApiResponse<ExpiredReservationsSummaryDto>> response =
                controller.expireStaleReservations(companyId, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(3, response.getBody().getData().getExpiredCount());
        assertEquals(new BigDecimal("3500.00"), response.getBody().getData().getTotalAmountReleased());
    }

    @Test
    @DisplayName("GET consumptions: Retrieves page of consumptions")
    void testGetCompanyConsumptions() {
        ReferralBudgetConsumptionDto item = ReferralBudgetConsumptionDto.builder()
                .id(1L)
                .consumptionReference("CONS-1")
                .amountConsumed(new BigDecimal("500.00"))
                .currency("USD")
                .build();

        Page<ReferralBudgetConsumptionDto> page = new PageImpl<>(List.of(item));
        Pageable pageable = PageRequest.of(0, 10);

        when(consumptionService.getConsumptions(eq(companyId), isNull(), eq(pageable), eq(authentication)))
                .thenReturn(page);

        ResponseEntity<ApiResponse<Page<ReferralBudgetConsumptionDto>>> response =
                controller.getCompanyConsumptions(companyId, pageable, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getData().getTotalElements());
    }
}

