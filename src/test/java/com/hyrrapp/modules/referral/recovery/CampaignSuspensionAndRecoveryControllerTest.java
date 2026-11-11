package com.hyrrapp.modules.referral.recovery;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.ReferralCampaignDto;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.recovery.controller.CampaignSuspensionAndRecoveryController;
import com.hyrrapp.modules.referral.recovery.dto.*;
import com.hyrrapp.modules.referral.recovery.enums.CampaignRecoveryStatus;
import com.hyrrapp.modules.referral.recovery.enums.CancellationReasonCode;
import com.hyrrapp.modules.referral.recovery.enums.RecoveryExecutionStatus;
import com.hyrrapp.modules.referral.recovery.enums.SuspensionReasonCode;
import com.hyrrapp.modules.referral.recovery.service.CampaignSuspensionAndRecoveryService;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 44: Campaign Suspension and Recovery Controller Tests")
class CampaignSuspensionAndRecoveryControllerTest {

    @Mock
    private CampaignSuspensionAndRecoveryService service;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private CampaignSuspensionAndRecoveryController controller;

    private Long companyId;
    private Long campaignId;

    @BeforeEach
    void setUp() {
        companyId = 100L;
        campaignId = 200L;
    }

    @Test
    @DisplayName("POST /suspend: Suspends campaign and returns updated DTO")
    void testSuspendCampaign() {
        SuspendCampaignRequest request = SuspendCampaignRequest.builder()
                .reasonCode(SuspensionReasonCode.ADMINISTRATIVE_HOLD)
                .reason("Temporary hold pending budget review")
                .build();

        ReferralCampaignDto dto = ReferralCampaignDto.builder()
                .id(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.SUSPENDED)
                .suspendedAt(LocalDateTime.now())
                .suspensionReason("Temporary hold pending budget review")
                .build();

        when(service.suspendCampaign(eq(companyId), eq(campaignId), any(SuspendCampaignRequest.class), eq(authentication)))
                .thenReturn(dto);

        ResponseEntity<ApiResponse<ReferralCampaignDto>> response =
                controller.suspendCampaign(companyId, campaignId, request, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals(ReferralCampaignStatus.SUSPENDED, response.getBody().getData().getStatus());
    }

    @Test
    @DisplayName("POST /resume: Resumes campaign and returns ACTIVE status")
    void testResumeCampaign() {
        ResumeCampaignRequest request = ResumeCampaignRequest.builder().notes("Resuming").build();

        ReferralCampaignDto dto = ReferralCampaignDto.builder()
                .id(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        when(service.resumeCampaign(eq(companyId), eq(campaignId), any(ResumeCampaignRequest.class), eq(authentication)))
                .thenReturn(dto);

        ResponseEntity<ApiResponse<ReferralCampaignDto>> response =
                controller.resumeCampaign(companyId, campaignId, request, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(ReferralCampaignStatus.ACTIVE, response.getBody().getData().getStatus());
    }

    @Test
    @DisplayName("POST /cancel: Cancels campaign and dispositions uncommitted reservations")
    void testCancelCampaign() {
        CancelCampaignRequest request = CancelCampaignRequest.builder()
                .reasonCode(CancellationReasonCode.POSITION_CLOSED)
                .reason("Position closed")
                .releaseUncommittedReservations(true)
                .build();

        CampaignCancellationStatusDto statusDto = CampaignCancellationStatusDto.builder()
                .campaignId(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.CANCELLED)
                .releasedReservationCount(2)
                .preservedReservationCount(1)
                .build();

        when(service.cancelCampaign(eq(companyId), eq(campaignId), any(CancelCampaignRequest.class), eq(authentication)))
                .thenReturn(statusDto);

        ResponseEntity<ApiResponse<CampaignCancellationStatusDto>> response =
                controller.cancelCampaign(companyId, campaignId, request, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(ReferralCampaignStatus.CANCELLED, response.getBody().getData().getStatus());
        assertEquals(2, response.getBody().getData().getReleasedReservationCount());
    }

    @Test
    @DisplayName("GET /cancellation-status: Retrieves campaign cancellation and reservation breakdown")
    void testGetCancellationStatus() {
        CampaignCancellationStatusDto statusDto = CampaignCancellationStatusDto.builder()
                .campaignId(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.CANCELLED)
                .totalAllocatedBudget(new BigDecimal("5000.00"))
                .availableBudget(new BigDecimal("3000.00"))
                .recoveryStatus(CampaignRecoveryStatus.PENDING)
                .build();

        when(service.getCancellationStatus(companyId, campaignId, authentication)).thenReturn(statusDto);

        ResponseEntity<ApiResponse<CampaignCancellationStatusDto>> response =
                controller.getCancellationStatus(companyId, campaignId, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(CampaignRecoveryStatus.PENDING, response.getBody().getData().getRecoveryStatus());
    }

    @Test
    @DisplayName("GET /recoverable-budget: Retrieves recoverable unused budget calculation")
    void testGetRecoverableBudget() {
        RecoverableBudgetDto dto = RecoverableBudgetDto.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .availableBudget(new BigDecimal("3000.00"))
                .recoverableAmount(new BigDecimal("3000.00"))
                .isEligibleForRecovery(true)
                .build();

        when(service.getRecoverableBudget(companyId, campaignId, authentication)).thenReturn(dto);

        ResponseEntity<ApiResponse<RecoverableBudgetDto>> response =
                controller.getRecoverableBudget(companyId, campaignId, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().getData().isEligibleForRecovery());
        assertEquals(new BigDecimal("3000.00"), response.getBody().getData().getRecoverableAmount());
    }

    @Test
    @DisplayName("POST /budget-recovery: Executes unused budget recovery")
    void testRecoverUnusedBudget() {
        RecoverUnusedBudgetRequest request = RecoverUnusedBudgetRequest.builder()
                .amount(new BigDecimal("1500.00"))
                .notes("Partial recovery")
                .build();

        CampaignBudgetRecoveryDto recoveryDto = CampaignBudgetRecoveryDto.builder()
                .id(1L)
                .recoveryReference("RECOV-12345")
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .recoveredAmount(new BigDecimal("1500.00"))
                .recoveryStatus(RecoveryExecutionStatus.COMPLETED)
                .build();

        when(service.recoverUnusedBudget(eq(companyId), eq(campaignId), any(RecoverUnusedBudgetRequest.class), eq(authentication)))
                .thenReturn(recoveryDto);

        ResponseEntity<ApiResponse<CampaignBudgetRecoveryDto>> response =
                controller.recoverUnusedBudget(companyId, campaignId, request, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("RECOV-12345", response.getBody().getData().getRecoveryReference());
        assertEquals(new BigDecimal("1500.00"), response.getBody().getData().getRecoveredAmount());
    }

    @Test
    @DisplayName("GET /budget-recoveries: Retrieves recovery history page")
    void testListRecoveries() {
        CampaignBudgetRecoveryDto recoveryDto = CampaignBudgetRecoveryDto.builder()
                .id(1L)
                .recoveryReference("RECOV-12345")
                .companyId(companyId)
                .campaignId(campaignId)
                .recoveredAmount(new BigDecimal("1500.00"))
                .build();

        Page<CampaignBudgetRecoveryDto> page = new PageImpl<>(List.of(recoveryDto));
        Pageable pageable = PageRequest.of(0, 20);

        when(service.listRecoveries(companyId, campaignId, pageable, authentication)).thenReturn(page);

        ResponseEntity<ApiResponse<Page<CampaignBudgetRecoveryDto>>> response =
                controller.listRecoveries(companyId, campaignId, pageable, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().getData().getContent().size());
    }
}

