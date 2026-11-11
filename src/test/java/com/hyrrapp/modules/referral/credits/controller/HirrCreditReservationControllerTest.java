package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditReservationState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
class HirrCreditReservationControllerTest {

    @Mock
    private HirrCreditReservationService reservationService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private HirrCreditReservationController controller;

    @Test
    @DisplayName("POST /reservations creates reservation successfully with 201 CREATED")
    void shouldCreateReservation() {
        CreateCreditReservationRequest req = CreateCreditReservationRequest.builder()
                .accountPositionId(100L)
                .amount(new BigDecimal("150.00"))
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .businessOperationType("CHECKOUT")
                .idempotencyKey("IDEM-CTRL-RES")
                .build();

        CreditReservationDto resDto = CreditReservationDto.builder()
                .reservationReference("CRES-CTRL-01")
                .reservedCreditAmount(new BigDecimal("150.00"))
                .reservationState(CreditReservationState.RESERVED)
                .idempotentReplay(false)
                .build();

        when(reservationService.createReservation(any(), any())).thenReturn(resDto);

        ResponseEntity<ApiResponse<CreditReservationDto>> response =
                controller.createReservation(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getReservationReference()).isEqualTo("CRES-CTRL-01");
    }

    @Test
    @DisplayName("POST /reservations/consume consumes active reservation")
    void shouldConsumeReservation() {
        ConsumeCreditReservationRequest req = ConsumeCreditReservationRequest.builder()
                .reservationReference("CRES-CTRL-01")
                .consumptionAmount(new BigDecimal("150.00"))
                .idempotencyKey("IDEM-CTRL-CONS")
                .build();

        CreditConsumptionResultDto resultDto = CreditConsumptionResultDto.builder()
                .reservationReference("CRES-CTRL-01")
                .consumedCreditAmount(new BigDecimal("150.00"))
                .reservationState(CreditReservationState.CONSUMED)
                .build();

        when(reservationService.consumeReservation(any(), any())).thenReturn(resultDto);

        ResponseEntity<ApiResponse<CreditConsumptionResultDto>> response =
                controller.consumeReservation(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getReservationState()).isEqualTo(CreditReservationState.CONSUMED);
    }

    @Test
    @DisplayName("POST /reservations/direct-consume executes atomic direct consumption")
    void shouldDirectConsume() {
        DirectCreditConsumptionRequest req = DirectCreditConsumptionRequest.builder()
                .accountPositionId(100L)
                .amount(new BigDecimal("75.00"))
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .businessOperationType("RESUME_PARSE")
                .idempotencyKey("IDEM-CTRL-DIRECT")
                .build();

        CreditConsumptionResultDto resultDto = CreditConsumptionResultDto.builder()
                .consumedCreditAmount(new BigDecimal("75.00"))
                .reservationState(CreditReservationState.CONSUMED)
                .build();

        when(reservationService.directConsume(any(), any())).thenReturn(resultDto);

        ResponseEntity<ApiResponse<CreditConsumptionResultDto>> response =
                controller.directConsume(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getConsumedCreditAmount()).isEqualByComparingTo("75.00");
    }

    @Test
    @DisplayName("POST /reservations/release releases reservation successfully")
    void shouldReleaseReservation() {
        ReleaseCreditReservationRequest req = ReleaseCreditReservationRequest.builder()
                .reservationReference("CRES-CTRL-01")
                .releaseReason("Cancelled")
                .idempotencyKey("IDEM-CTRL-REL")
                .build();

        CreditReservationReleaseResultDto resultDto = CreditReservationReleaseResultDto.builder()
                .reservationReference("CRES-CTRL-01")
                .releasedAmount(new BigDecimal("150.00"))
                .reservationState(CreditReservationState.RELEASED)
                .build();

        when(reservationService.releaseReservation(any(), any())).thenReturn(resultDto);

        ResponseEntity<ApiResponse<CreditReservationReleaseResultDto>> response =
                controller.releaseReservation(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getReleasedAmount()).isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("POST /reversals reverses transaction via compensating entry")
    void shouldReverseTransaction() {
        ReverseCreditTransactionRequest req = ReverseCreditTransactionRequest.builder()
                .originalTransactionReference("CTX-ORIG-100")
                .reversalAmount(new BigDecimal("100.00"))
                .reversalReasonNotes("Refund")
                .idempotencyKey("IDEM-CTRL-REV")
                .build();

        CreditTransactionReversalDto resultDto = CreditTransactionReversalDto.builder()
                .originalTransactionReference("CTX-ORIG-100")
                .compensatingTransactionReference("CTX-COMP-100")
                .compensatingTransactionType(HirrCreditTransactionType.REDEMPTION_REFUND)
                .reversalAmount(new BigDecimal("100.00"))
                .build();

        when(reservationService.reverseTransaction(any(), any())).thenReturn(resultDto);

        ResponseEntity<ApiResponse<CreditTransactionReversalDto>> response =
                controller.reverseTransaction(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getCompensatingTransactionReference()).isEqualTo("CTX-COMP-100");
    }

    @Test
    @DisplayName("GET /reservations/{ref} retrieves reservation")
    void shouldGetReservation() {
        CreditReservationDto resDto = CreditReservationDto.builder()
                .reservationReference("CRES-CTRL-01")
                .reservedCreditAmount(new BigDecimal("150.00"))
                .build();

        when(reservationService.getReservationByReference(eq("CRES-CTRL-01"), any())).thenReturn(resDto);

        ResponseEntity<ApiResponse<CreditReservationDto>> response =
                controller.getReservation("CRES-CTRL-01", authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getReservationReference()).isEqualTo("CRES-CTRL-01");
    }

    @Test
    @DisplayName("POST /reservations/sweep-expired executes sweep")
    void shouldSweepExpiredReservations() {
        ReservationExpirationSweepResultDto sweepDto = ReservationExpirationSweepResultDto.builder()
                .sweepId("SWEEP-EXP-01")
                .processedCount(3)
                .releasedCount(3)
                .totalCreditsReleased(new BigDecimal("450.00"))
                .build();

        when(reservationService.sweepExpiredReservations(any(), any())).thenReturn(sweepDto);

        ResponseEntity<ApiResponse<ReservationExpirationSweepResultDto>> response =
                controller.sweepExpiredReservations(50, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getReleasedCount()).isEqualTo(3);
    }
}

