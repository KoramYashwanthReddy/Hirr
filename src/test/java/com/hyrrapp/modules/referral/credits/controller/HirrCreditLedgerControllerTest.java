package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HirrCreditLedgerControllerTest {

    @Mock
    private HirrCreditLedgerService ledgerService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private HirrCreditLedgerController controller;

    @Test
    @DisplayName("GET /transactions/{transactionReference} returns transaction details")
    void shouldRetrieveTransactionByReference() {
        HirrCreditLedgerTransactionDto txDto = HirrCreditLedgerTransactionDto.builder()
                .id(1L)
                .transactionReference("CTX-ABC123456789")
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("100.00"))
                .signedCreditDelta(new BigDecimal("100.00"))
                .availableAfter(new BigDecimal("100.00"))
                .transactionStatus("COMMITTED")
                .createdAt(LocalDateTime.now())
                .build();

        when(ledgerService.getTransactionByReference("CTX-ABC123456789", authentication)).thenReturn(txDto);

        ResponseEntity<ApiResponse<HirrCreditLedgerTransactionDto>> response =
                controller.getTransactionByReference("CTX-ABC123456789", authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getTransactionReference()).isEqualTo("CTX-ABC123456789");
    }

    @Test
    @DisplayName("GET /wallets/{walletReference}/transactions returns paginated transactions")
    void shouldRetrieveWalletTransactionsPaginated() {
        HirrCreditLedgerTransactionDto txDto = HirrCreditLedgerTransactionDto.builder()
                .id(1L)
                .transactionReference("CTX-PAGED-100")
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(new BigDecimal("50.00"))
                .transactionStatus("COMMITTED")
                .build();

        Page<HirrCreditLedgerTransactionDto> pagedResult = new PageImpl<>(List.of(txDto));
        when(ledgerService.getWalletTransactions(eq("HCA-USR-77-ACTIVE"), any(), any(Pageable.class), eq(authentication)))
                .thenReturn(pagedResult);

        ResponseEntity<ApiResponse<Page<HirrCreditLedgerTransactionDto>>> response =
                controller.getWalletTransactions("HCA-USR-77-ACTIVE", null, PageRequest.of(0, 20), authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getContent()).hasSize(1);
        assertThat(response.getBody().getData().getContent().get(0).getTransactionReference()).isEqualTo("CTX-PAGED-100");
    }

    @Test
    @DisplayName("GET /wallets/{walletReference}/summary returns balance integrity summary")
    void shouldRetrieveWalletSummary() {
        HirrCreditLedgerSummaryDto summaryDto = HirrCreditLedgerSummaryDto.builder()
                .walletReference("HCA-USR-77-ACTIVE")
                .accountPositionId(10L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("500.00"))
                .reservedCredits(new BigDecimal("50.00"))
                .pendingCredits(new BigDecimal("100.00"))
                .totalPostedBalance(new BigDecimal("550.00"))
                .totalActiveBalance(new BigDecimal("650.00"))
                .totalTransactionsCount(12L)
                .build();

        when(ledgerService.getWalletSummary("HCA-USR-77-ACTIVE", authentication)).thenReturn(summaryDto);

        ResponseEntity<ApiResponse<HirrCreditLedgerSummaryDto>> response =
                controller.getWalletSummary("HCA-USR-77-ACTIVE", authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getTotalPostedBalance()).isEqualByComparingTo("550.00");
        assertThat(response.getBody().getData().getTotalTransactionsCount()).isEqualTo(12L);
    }

    @Test
    @DisplayName("POST /admin/adjust commits administrative adjustment")
    void shouldRecordAdminAdjustment() {
        AdminCreditAdjustmentRequest req = AdminCreditAdjustmentRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .creditDelta(new BigDecimal("50.00"))
                .increaseBalance(true)
                .reason("Admin courtesy adjustment")
                .idempotencyKey("IDEM-CTRL-ADJ-1")
                .build();

        HirrCreditLedgerTransactionDto resultDto = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-ADMIN-ADJ-001")
                .transactionType(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT)
                .creditQuantity(new BigDecimal("50.00"))
                .signedCreditDelta(new BigDecimal("50.00"))
                .build();

        when(ledgerService.recordAdminAdjustment(req, authentication)).thenReturn(resultDto);

        ResponseEntity<ApiResponse<HirrCreditLedgerTransactionDto>> response =
                controller.recordAdminAdjustment(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getTransactionReference()).isEqualTo("CTX-ADMIN-ADJ-001");
    }

    @Test
    @DisplayName("POST /admin/correct commits reconciliation correction")
    void shouldRecordReconciliationCorrection() {
        ReconciliationCorrectionRequest req = ReconciliationCorrectionRequest.builder()
                .walletReference("HCA-USR-77-ACTIVE")
                .creditDelta(new BigDecimal("15.00"))
                .creditAccount(true)
                .reason("Reconciliation fix")
                .idempotencyKey("IDEM-CTRL-CORR-1")
                .build();

        HirrCreditLedgerTransactionDto resultDto = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-CORR-001")
                .transactionType(HirrCreditTransactionType.CORRECTION_TRANSACTION)
                .creditQuantity(new BigDecimal("15.00"))
                .signedCreditDelta(new BigDecimal("15.00"))
                .build();

        when(ledgerService.recordReconciliationCorrection(req, authentication)).thenReturn(resultDto);

        ResponseEntity<ApiResponse<HirrCreditLedgerTransactionDto>> response =
                controller.recordReconciliationCorrection(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getTransactionReference()).isEqualTo("CTX-CORR-001");
    }
}

