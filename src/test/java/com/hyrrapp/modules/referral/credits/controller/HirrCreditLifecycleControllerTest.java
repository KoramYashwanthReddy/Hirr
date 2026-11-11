package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLifecycleService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HirrCreditLifecycleControllerTest {

    @Mock
    private HirrCreditLifecycleService lifecycleService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private HirrCreditLifecycleController controller;

    @Test
    @DisplayName("POST /mature-sweep executes maturation sweep successfully")
    void shouldExecuteMaturationSweep() {
        CreditLifecycleSweepRequest req = CreditLifecycleSweepRequest.builder()
                .batchSize(50)
                .build();

        CreditMaturationSweepResultDto resultDto = CreditMaturationSweepResultDto.builder()
                .sweepId("SWEEP-MAT-01")
                .processedCount(10)
                .maturedCount(8)
                .totalCreditsMatured(new BigDecimal("4000.00"))
                .build();

        when(lifecycleService.executeMaturationSweep(any(), any())).thenReturn(resultDto);

        ResponseEntity<ApiResponse<CreditMaturationSweepResultDto>> response =
                controller.executeMaturationSweep(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getMaturedCount()).isEqualTo(8);
        assertThat(response.getBody().getData().getTotalCreditsMatured()).isEqualByComparingTo("4000.00");
    }

    @Test
    @DisplayName("POST /expire-sweep executes expiration sweep successfully")
    void shouldExecuteExpirationSweep() {
        CreditLifecycleSweepRequest req = CreditLifecycleSweepRequest.builder()
                .batchSize(50)
                .build();

        CreditExpirationSweepResultDto resultDto = CreditExpirationSweepResultDto.builder()
                .sweepId("SWEEP-EXP-01")
                .processedCount(5)
                .expiredCount(5)
                .totalCreditsExpired(new BigDecimal("2500.00"))
                .build();

        when(lifecycleService.executeExpirationSweep(any(), any())).thenReturn(resultDto);

        ResponseEntity<ApiResponse<CreditExpirationSweepResultDto>> response =
                controller.executeExpirationSweep(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getExpiredCount()).isEqualTo(5);
        assertThat(response.getBody().getData().getTotalCreditsExpired()).isEqualByComparingTo("2500.00");
    }

    @Test
    @DisplayName("POST /awards/{ref}/mature matures single award successfully")
    void shouldMatureSingleAward() {
        CreditMaturationRequest req = CreditMaturationRequest.builder()
                .idempotencyKey("MAT-CTRL-01")
                .build();

        CreditAwardLifecycleDetailDto resultDto = CreditAwardLifecycleDetailDto.builder()
                .creditAwardReference("RCA-CTRL-01")
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .creditQuantity(new BigDecimal("500.00"))
                .availableCreditQuantity(new BigDecimal("500.00"))
                .build();

        when(lifecycleService.matureSingleAward(eq("RCA-CTRL-01"), any(), any())).thenReturn(resultDto);

        ResponseEntity<ApiResponse<CreditAwardLifecycleDetailDto>> response =
                controller.matureSingleAward("RCA-CTRL-01", req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getLifecycleState()).isEqualTo(CreditRewardLifecycleState.AVAILABLE);
    }

    @Test
    @DisplayName("POST /awards/{ref}/expire expires single award successfully")
    void shouldExpireSingleAward() {
        CreditExpirationRequest req = CreditExpirationRequest.builder()
                .idempotencyKey("EXP-CTRL-01")
                .build();

        CreditAwardLifecycleDetailDto resultDto = CreditAwardLifecycleDetailDto.builder()
                .creditAwardReference("RCA-CTRL-01")
                .lifecycleState(CreditRewardLifecycleState.EXPIRED)
                .creditQuantity(new BigDecimal("500.00"))
                .availableCreditQuantity(BigDecimal.ZERO)
                .expiredCreditQuantity(new BigDecimal("500.00"))
                .build();

        when(lifecycleService.expireSingleAward(eq("RCA-CTRL-01"), any(), any())).thenReturn(resultDto);

        ResponseEntity<ApiResponse<CreditAwardLifecycleDetailDto>> response =
                controller.expireSingleAward("RCA-CTRL-01", req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getLifecycleState()).isEqualTo(CreditRewardLifecycleState.EXPIRED);
    }

    @Test
    @DisplayName("GET /pending returns paginated pending credit awards")
    void shouldGetPendingAwards() {
        CreditAwardLifecycleDetailDto dto = CreditAwardLifecycleDetailDto.builder()
                .creditAwardReference("RCA-PEND-01")
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .build();

        Page<CreditAwardLifecycleDetailDto> page = new PageImpl<>(List.of(dto));
        when(lifecycleService.getPendingAwards(any(), any(), any(), any())).thenReturn(page);

        ResponseEntity<ApiResponse<Page<CreditAwardLifecycleDetailDto>>> response =
                controller.getPendingAwards(10L, null, PageRequest.of(0, 10), authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getContent()).hasSize(1);
    }

    @Test
    @DisplayName("GET /summary returns diagnostic audit summary")
    void shouldGetLifecycleAuditSummary() {
        CreditLifecycleAuditSummaryDto summaryDto = CreditLifecycleAuditSummaryDto.builder()
                .companyId(10L)
                .totalPendingAwards(12)
                .totalPendingCredits(new BigDecimal("6000.00"))
                .totalAvailableAwards(25)
                .totalAvailableCredits(new BigDecimal("12500.00"))
                .build();

        when(lifecycleService.getLifecycleAuditSummary(eq(10L), any())).thenReturn(summaryDto);

        ResponseEntity<ApiResponse<CreditLifecycleAuditSummaryDto>> response =
                controller.getLifecycleAuditSummary(10L, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getTotalPendingAwards()).isEqualTo(12);
        assertThat(response.getBody().getData().getTotalAvailableCredits()).isEqualByComparingTo("12500.00");
    }

    @Test
    @DisplayName("POST /awards/{ref}/reconcile reconciles lifecycle state")
    void shouldReconcileLifecycle() {
        CreditAwardLifecycleDetailDto resultDto = CreditAwardLifecycleDetailDto.builder()
                .creditAwardReference("RCA-REC-01")
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .build();

        when(lifecycleService.reconcileInconsistentLifecycle(eq("RCA-REC-01"), any())).thenReturn(resultDto);

        ResponseEntity<ApiResponse<CreditAwardLifecycleDetailDto>> response =
                controller.reconcileLifecycle("RCA-REC-01", authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getLifecycleState()).isEqualTo(CreditRewardLifecycleState.AVAILABLE);
    }
}

