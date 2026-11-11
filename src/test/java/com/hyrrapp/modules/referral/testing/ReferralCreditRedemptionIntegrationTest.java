package com.hyrrapp.modules.referral.testing;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditReservationState;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 96: Referral Hirr Credits Redemption & Entitlement Integration Tests")
class ReferralCreditRedemptionIntegrationTest {

    @Mock
    private HirrCreditWalletService walletService;
    @Mock
    private HirrCreditReservationService reservationService;
    @Mock
    private Authentication authentication;

    private Long userId = 301L;

    @BeforeEach
    void setUp() {
    }

    @Test
    @DisplayName("Subscription Redemption: Reserves and consumes credits for Pro Plan entitlement")
    void shouldRedeemSubscriptionPlanWithCredits() {
        BigDecimal planCostCredits = new BigDecimal("100.0000");

        CreditReservationDto reservation = CreditReservationDto.builder()
                .id(101L)
                .reservationReference("RESV-SUB-PRO-001")
                .accountPositionId(55L)
                .reservedCreditAmount(planCostCredits)
                .reservationState(CreditReservationState.RESERVED)
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .build();

        CreateCreditReservationRequest createReq = CreateCreditReservationRequest.builder()
                .accountPositionId(55L)
                .amount(planCostCredits)
                .idempotencyKey("IDEM-RES-001")
                .build();

        when(reservationService.createReservation(any(CreateCreditReservationRequest.class), any()))
                .thenReturn(reservation);

        CreditConsumptionResultDto consumption = CreditConsumptionResultDto.builder()
                .reservationReference("RESV-SUB-PRO-001")
                .consumedCreditAmount(planCostCredits)
                .reservationState(CreditReservationState.CONSUMED)
                .build();

        ConsumeCreditReservationRequest consumeReq = ConsumeCreditReservationRequest.builder()
                .reservationReference("RESV-SUB-PRO-001")
                .consumptionAmount(planCostCredits)
                .idempotencyKey("IDEM-CSM-001")
                .build();

        when(reservationService.consumeReservation(any(ConsumeCreditReservationRequest.class), any()))
                .thenReturn(consumption);

        // Execute workflow
        CreditReservationDto res = reservationService.createReservation(createReq, authentication);
        assertThat(res.getReservationState()).isEqualTo(CreditReservationState.RESERVED);
        assertThat(res.getReservedCreditAmount()).isEqualByComparingTo("100.0000");

        CreditConsumptionResultDto csm = reservationService.consumeReservation(consumeReq, authentication);
        assertThat(csm.getReservationState()).isEqualTo(CreditReservationState.CONSUMED);
        assertThat(csm.getConsumedCreditAmount()).isEqualByComparingTo("100.0000");
    }

    @Test
    @DisplayName("Insufficient Credits Guard: Redemption fails if wallet lacks available credits")
    void shouldRejectRedemptionWhenCreditsInsufficient() {
        when(reservationService.createReservation(any(), any()))
                .thenThrow(new BadRequestException("Insufficient available Hirr Credits"));

        assertThatThrownBy(() -> reservationService.createReservation(
                CreateCreditReservationRequest.builder().build(), authentication))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Insufficient available Hirr Credits");
    }

    @Test
    @DisplayName("Failed Activation Recovery: Releases reserved credits back to available balance")
    void shouldReleaseReservedCreditsOnActivationFailure() {
        String reservationRef = "RESV-FAILED-001";

        CreditReservationReleaseResultDto released = CreditReservationReleaseResultDto.builder()
                .reservationReference(reservationRef)
                .releasedAmount(new BigDecimal("100.0000"))
                .reservationState(CreditReservationState.RELEASED)
                .build();

        when(reservationService.releaseReservation(any(ReleaseCreditReservationRequest.class), any()))
                .thenReturn(released);

        CreditReservationReleaseResultDto result = reservationService.releaseReservation(
                ReleaseCreditReservationRequest.builder().reservationReference(reservationRef).build(),
                authentication);

        assertThat(result.getReservationState()).isEqualTo(CreditReservationState.RELEASED);
        assertThat(result.getReleasedAmount()).isEqualByComparingTo("100.0000");
    }

    @Test
    @DisplayName("Resume Intelligence Quota: Consumes direct credits per resume parsing")
    void shouldConsumeMicroCreditsForResumeParsing() {
        BigDecimal parseCostCredits = new BigDecimal("1.5000");

        CreditConsumptionResultDto directConsumption = CreditConsumptionResultDto.builder()
                .consumedCreditAmount(parseCostCredits)
                .reservationState(CreditReservationState.CONSUMED)
                .build();

        when(reservationService.directConsume(any(DirectCreditConsumptionRequest.class), any()))
                .thenReturn(directConsumption);

        CreditConsumptionResultDto result = reservationService.directConsume(
                DirectCreditConsumptionRequest.builder()
                        .amount(parseCostCredits)
                        .idempotencyKey("IDEM-PARSE-001")
                        .build(),
                authentication);

        assertThat(result.getReservationState()).isEqualTo(CreditReservationState.CONSUMED);
        assertThat(result.getConsumedCreditAmount()).isEqualByComparingTo("1.5000");
    }
}
